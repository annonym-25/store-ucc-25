/*
Copyright 2025.

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
*/

package controller

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	storev1alpha1 "store/api/v1alpha1"
	"store/internal/providers"
	"fmt"
	appsv1 "k8s.io/api/apps/v1"
	corev1 "k8s.io/api/core/v1"
	apierrors "k8s.io/apimachinery/pkg/api/errors"
	"k8s.io/apimachinery/pkg/api/resource"
	metav1 "k8s.io/apimachinery/pkg/apis/meta/v1"
	"k8s.io/apimachinery/pkg/runtime"
	"k8s.io/apimachinery/pkg/types"
	"k8s.io/apimachinery/pkg/util/intstr"
	"k8s.io/utils/pointer"
	ctrl "sigs.k8s.io/controller-runtime"
	"sigs.k8s.io/controller-runtime/pkg/client"
	"sigs.k8s.io/controller-runtime/pkg/controller/controllerutil"
	"sigs.k8s.io/controller-runtime/pkg/handler"
	logf "sigs.k8s.io/controller-runtime/pkg/log"
	"sigs.k8s.io/controller-runtime/pkg/reconcile"
)

// STOREServiceReconciler reconciles a STOREService object
type STOREServiceReconciler struct {
	client.Client
	Scheme *runtime.Scheme
}

// StorageConfig is a value holder for provider configs
type StorageConfig struct {
	Providers []map[string]string `json:"providers"`
}

// +kubebuilder:rbac:groups=store,resources=storeservices,verbs=get;list;watch;create;update;patch;delete
// +kubebuilder:rbac:groups=store,resources=storeservices/status,verbs=get;update;patch
// +kubebuilder:rbac:groups=store,resources=storeservices/finalizers,verbs=update
// +kubebuilder:rbac:groups=apps,resources=deployments,verbs=get;list;watch;create;update;patch;delete
// +kubebuilder:rbac:groups=core,resources=services,verbs=get;list;watch;create;update;patch;delete
// +kubebuilder:rbac:groups=core,resources=persistentvolumeclaims,verbs=get;list;watch;create;update;patch;delete

// Reconcile is part of the main kubernetes reconciliation loop which aims to
// move the current state of the cluster closer to the desired state.
// TODO(user): Modify the Reconcile function to compare the state specified by
// the STOREService object against the actual cluster state, and then
// perform operations to make the cluster state reflect the state specified by
// the user.
//
// For more details, check Reconcile and its Result here:
// - https://pkg.go.dev/sigs.k8s.io/controller-runtime@v0.21.0/pkg/reconcile
func (r *STOREServiceReconciler) Reconcile(ctx context.Context, req ctrl.Request) (ctrl.Result, error) {
	var log = logf.FromContext(ctx)
	log.Info("Reconciling STOREService", "name", req.NamespacedName)
	store := &storev1alpha1.STOREService{}
	err := r.Get(ctx, req.NamespacedName, store)
	if err != nil {
		return ctrl.Result{}, client.IgnoreNotFound(err)
	}

	var config StorageConfig
	for _, ref := range store.Spec.StorageProviderRefs {
		var provider storev1alpha1.StorageProvider
		if err := r.Get(ctx, types.NamespacedName{
			Namespace: store.Namespace,
			Name:      ref.Name,
		}, &provider); err != nil {
			log.Error(err, "Failed to fetch StorageProvider", "name", ref.Name)
			continue
		}
		pHandler, err := providers.Get(provider.Spec.Type)
		if err != nil {
			log.Error(err, "Failed to get handler for StorageProvider", "name", ref.Name)
			continue
		}
		handlerConfig, err := pHandler.Config(ctx, &provider)
		if err != nil {
			log.Error(err, "Failed to get handler config for StorageProvider", "name", ref.Name)
			continue
		}

		config.Providers = append(config.Providers, handlerConfig)
	}
	configBytes, err := json.Marshal(config)
	if err != nil {
		log.Error(err, "Failed to serialize StorageConfig: %v")
		return ctrl.Result{}, err
	}

	configString := string(configBytes)

	labels := map[string]string{
		"app": "store-" + store.Name,
	}

	deployment := &appsv1.Deployment{
		ObjectMeta: metav1.ObjectMeta{
			Name:      "store-" + store.Name,
			Namespace: store.Namespace,
		},
	}
	pvcName := "redis-data-" + store.Name

	if store.Spec.RedisSidecar != nil && store.Spec.RedisSidecar.Persistent {
		log.Info("Creating PVC", "name", pvcName)
		pvc := &corev1.PersistentVolumeClaim{
			ObjectMeta: metav1.ObjectMeta{
				Name:      pvcName,
				Namespace: store.Namespace,
			},
		}

		_, err := controllerutil.CreateOrUpdate(ctx, r.Client, pvc, func() error {
			pvc.Spec.AccessModes = []corev1.PersistentVolumeAccessMode{
				corev1.ReadWriteOnce,
			}
			pvc.Spec.Resources = corev1.VolumeResourceRequirements{
				Requests: corev1.ResourceList{
					corev1.ResourceStorage: resource.MustParse("1Gi"),
				},
			}
			return ctrl.SetControllerReference(store, pvc, r.Scheme)
		})
		if err != nil {
			log.Error(err, "Failed to create or update PVC")
			return ctrl.Result{}, err
		}
	}

	log.Info("Creating Deployment", "name", deployment.Name)

	if err := ctrl.SetControllerReference(store, deployment, r.Scheme); err != nil {
		log.Error(err, "Failed to set controller reference for Deployment")
		return ctrl.Result{}, err
	}

	_, err = controllerutil.CreateOrUpdate(ctx, r.Client, deployment, func() error {
		env := []corev1.EnvVar{
			{
				Name:  "STORAGE_PROVIDERS",
				Value: configString,
			},
		}
		if store.Spec.RedisSidecar != nil {
			env = append(env,
				corev1.EnvVar{Name: "REDIS_HOST", Value: "localhost"},
				corev1.EnvVar{Name: "REDIS_PORT", Value: "6379"},
			)
		}

		containers := []corev1.Container{
			{
				Name:  "store",
				Image: store.Spec.Image,
				Ports: []corev1.ContainerPort{{
					ContainerPort: store.Spec.Port,
				}},
				Env: env,
			},
		}

		if store.Spec.RedisSidecar != nil {
			redis := store.Spec.RedisSidecar
			redisContainer := corev1.Container{
				Name:  "redis",
				Image: redis.Image,
				Args:  redis.AdditionalArgs,
				Ports: []corev1.ContainerPort{{
					ContainerPort: 6379,
				}},
			}
			resources := corev1.ResourceRequirements{}
			if redis.MemoryLimit != "" || redis.CPURequest != "" {
				resources.Requests = corev1.ResourceList{}
				resources.Limits = corev1.ResourceList{}

				if redis.MemoryLimit != "" {
					quantity, err := resource.ParseQuantity(redis.MemoryLimit)
					if err == nil {
						resources.Limits[corev1.ResourceMemory] = quantity
					} else {
						log.Info("Cannot read redisSideCar.memoryLimit, ignoring")
					}
				}

				if redis.CPURequest != "" {
					quantity, err := resource.ParseQuantity(redis.CPURequest)
					if err == nil {
						resources.Requests[corev1.ResourceCPU] = quantity
					} else {
						log.Info("Cannot read redisSideCar.cpuRequest, ignoring")
					}
				}
				redisContainer.Resources = resources
			}
			if redis.Persistent {
				redisContainer.VolumeMounts = []corev1.VolumeMount{{
					Name:      "redis-data",
					MountPath: "/data",
				}}
			}
			containers = append(containers, redisContainer)
		}

		volumes := []corev1.Volume{}
		if store.Spec.RedisSidecar != nil && store.Spec.RedisSidecar.Persistent {
			volumes = append(volumes, corev1.Volume{
				Name: "redis-data",
				VolumeSource: corev1.VolumeSource{
					PersistentVolumeClaim: &corev1.PersistentVolumeClaimVolumeSource{
						ClaimName: pvcName,
					},
				},
			})
		}

		deployment.Spec = appsv1.DeploymentSpec{
			Replicas: pointer.Int32(1),
			Selector: &metav1.LabelSelector{
				MatchLabels: labels,
			},
			Template: corev1.PodTemplateSpec{
				ObjectMeta: metav1.ObjectMeta{
					Labels: labels,
					Annotations: map[string]string{
						"store/config-hash": computeHash(configBytes),
					},
				},
				Spec: corev1.PodSpec{
					Containers: containers,
					Volumes:    volumes,
				},
			},
		}

		return ctrl.SetControllerReference(store, deployment, r.Scheme)
	})

	if err != nil {
		log.Error(err, "Failed to create or update deployment")
		return ctrl.Result{}, err
	}

	service := &corev1.Service{
		ObjectMeta: metav1.ObjectMeta{
			Name:      "store-" + store.Name,
			Namespace: store.Namespace,
		},
		Spec: corev1.ServiceSpec{
			Selector: labels,
			Ports: []corev1.ServicePort{{
				Port:       80,
				TargetPort: intstr.FromInt32(store.Spec.Port),
			}},
			Type: corev1.ServiceType(store.Spec.ServiceType),
		},
	}
	log.Info("Creating Service", "name", service.Name)
	if err := ctrl.SetControllerReference(store, service, r.Scheme); err != nil {
		log.Error(err, "Failed to set controller reference for Service")
		return ctrl.Result{}, err
	}
	if err := r.Create(ctx, service); err != nil && !apierrors.IsAlreadyExists(err) {
		log.Error(err, "Failed to create Service")
		return ctrl.Result{}, err
	}

	fqdn := fmt.Sprintf("http://%s.%s.svc.cluster.local", service.Name, store.Namespace)
	if store.Status.Address != fqdn {
		store.Status.Address = fqdn
		_ = r.Status().Update(ctx, store)
	}

	return ctrl.Result{}, nil
}

// Trick to update the deployment automatically
func computeHash(data []byte) string {
	h := sha256.Sum256(data)
	return hex.EncodeToString(h[:])
}

// SetupWithManager sets up the controller with the Manager.
func (r *STOREServiceReconciler) SetupWithManager(mgr ctrl.Manager) error {
	if err := mgr.GetFieldIndexer().IndexField(
		context.Background(),
		&storev1alpha1.STOREService{},
		".spec.storageProviderRefs",
		func(obj client.Object) []string {
			store := obj.(*storev1alpha1.STOREService)
			names := []string{}
			for _, ref := range store.Spec.StorageProviderRefs {
				names = append(names, ref.Name)
			}
			return names
		},
	); err != nil {
		return err
	}
	return ctrl.NewControllerManagedBy(mgr).
		For(&storev1alpha1.STOREService{}).
		Watches(
			&storev1alpha1.StorageProvider{},
			handler.EnqueueRequestsFromMapFunc(func(ctx context.Context, obj client.Object) []reconcile.Request {
				var list storev1alpha1.STOREServiceList
				if err := r.List(ctx, &list, client.MatchingFields{
					".spec.storageProviderRefs": obj.GetName(),
				}); err != nil {
					return nil
				}

				var requests []reconcile.Request
				for _, s := range list.Items {
					requests = append(requests, reconcile.Request{
						NamespacedName: types.NamespacedName{
							Namespace: s.Namespace,
							Name:      s.Name,
						},
					})
				}
				return requests
			}),
		).
		Named("storeservice").
		Complete(r)
}
