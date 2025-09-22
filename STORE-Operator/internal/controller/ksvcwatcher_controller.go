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
	storev1alpha1 "store/api/v1alpha1"
	"fmt"
	"github.com/go-logr/logr"
	corev1 "k8s.io/api/core/v1"
	apierrors "k8s.io/apimachinery/pkg/api/errors"
	"k8s.io/apimachinery/pkg/fields"
	"k8s.io/apimachinery/pkg/runtime"
	"k8s.io/apimachinery/pkg/runtime/schema"
	"k8s.io/apimachinery/pkg/types"
	flowsv1 "knative.dev/eventing/pkg/apis/flows/v1"
	servingv1 "knative.dev/serving/pkg/apis/serving/v1"
	ctrl "sigs.k8s.io/controller-runtime"
	"sigs.k8s.io/controller-runtime/pkg/client"
	"sigs.k8s.io/controller-runtime/pkg/handler"
	logf "sigs.k8s.io/controller-runtime/pkg/log"
	"sigs.k8s.io/controller-runtime/pkg/reconcile"
	"time"
)

// KsvcWatcherReconciler reconciles a KsvcWatcher object
type KsvcWatcherReconciler struct {
	client.Client
	Scheme *runtime.Scheme
}

// +kubebuilder:rbac:groups=store,resources=ksvcwatchers,verbs=get;list;watch;create;update;patch;delete
// +kubebuilder:rbac:groups=store,resources=ksvcwatchers/status,verbs=get;update;patch
// +kubebuilder:rbac:groups=store,resources=ksvcwatchers/finalizers,verbs=update
// +kubebuilder:rbac:groups=serving.knative.dev,resources=services,verbs=get;list;watch;update
// +kubebuilder:rbac:groups=store,resources=storeservices,verbs=get;list;watch
// +kubebuilder:rbac:groups=flows.knative.dev,resources=sequences,verbs=get;list;watch
// +kubebuilder:rbac:groups=flows.knative.dev,resources=parallels,verbs=get;list;watch

// Reconcile is part of the main kubernetes reconciliation loop which aims to
// move the current state of the cluster closer to the desired state.
// the KsvcWatcher object against the actual cluster state, and then
// perform operations to make the cluster state reflect the state specified by
// the user.
//
// For more details, check Reconcile and its Result here:
// - https://pkg.go.dev/sigs.k8s.io/controller-runtime@v0.21.0/pkg/reconcile
func (r *KsvcWatcherReconciler) Reconcile(ctx context.Context, req ctrl.Request) (ctrl.Result, error) {
	log := logf.FromContext(ctx)
	var ksvc servingv1.Service
	if err := r.Get(ctx, req.NamespacedName, &ksvc); err != nil {
		return ctrl.Result{}, client.IgnoreNotFound(err)
	}

	namespace := ksvc.Namespace

	storeURL, err := r.resolveStoreServiceURL(ctx, namespace, log)
	if err != nil {
		return ctrl.Result{}, client.IgnoreNotFound(err)
	}

	if storeURL == "" {
		return ctrl.Result{RequeueAfter: 10 * time.Second}, nil
	}

	workflowQualifiedName, err := r.resolveWorkflowName(ctx, &ksvc, log)
	if err != nil {
		return ctrl.Result{}, err
	}

	qualifiedName := fmt.Sprintf("%s.%s", namespace, ksvc.Name)
	modified := false

	for i, container := range ksvc.Spec.Template.Spec.Containers {
		modifiedContainer := false

		modifiedContainer = injectEnvVar(&ksvc.Spec.Template.Spec.Containers[i], "STORE_SERVICE_URL", storeURL) || modifiedContainer
		modifiedContainer = injectEnvVar(&ksvc.Spec.Template.Spec.Containers[i], "STORE_FUNCTION_NAME", qualifiedName) || modifiedContainer
		if workflowQualifiedName != "" {
			modifiedContainer = injectEnvVar(&ksvc.Spec.Template.Spec.Containers[i], "STORE_WORKFLOW_NAME", workflowQualifiedName) || modifiedContainer
		} else {
			for j, env := range container.Env {
				if env.Name == "STORE_WORKFLOW_NAME" {
					// Remove by slicing
					ksvc.Spec.Template.Spec.Containers[i].Env = append(
						container.Env[:j], container.Env[j+1:]...,
					)
					modifiedContainer = true
					break
				}
			}
		}

		if modifiedContainer {
			log.Info("Injected env vars into container",
				"ksvc", ksvc.Name,
				"namespace", ksvc.Namespace,
				"container", container.Name,
				"storeServiceURL", storeURL,
				"storeFunctionName", qualifiedName,
				"storeWorkflowName", workflowQualifiedName,
			)
			modified = true
		}
	}

	if modified {
		if err := r.Update(ctx, &ksvc); err != nil {
			log.Error(err, "Failed to update ksvc with injected env var", "ksvc", ksvc.Name, "namespace", ksvc.Namespace)
			return ctrl.Result{}, err
		}
	}

	return ctrl.Result{}, nil
}

func (r *KsvcWatcherReconciler) resolveStoreServiceURL(ctx context.Context, namespace string, log logr.Logger) (string, error) {
	var storeServices storev1alpha1.STOREServiceList
	if err := r.List(ctx, &storeServices, &client.ListOptions{Namespace: namespace}); err != nil {
		log.Error(err, "Failed to list StoreServices")
		return "", err
	}

	if len(storeServices.Items) == 0 {
		log.Info("No StoreService found", "namespace", namespace)
		return "", apierrors.NewNotFound(schema.GroupResource{
			Group:    "store",
			Resource: "storeservices",
		}, "storeservice")
	}

	if len(storeServices.Items) > 1 {
		log.Info("Multiple StoreServices found; using the first", "count", len(storeServices.Items))
	}

	if addr := storeServices.Items[0].Status.Address; addr != "" {
		return addr, nil
	}

	log.Info("StoreService has no address", "name", storeServices.Items[0].Name, "namespace", storeServices.Items[0].Namespace)
	return "", nil
}

func (r *KsvcWatcherReconciler) resolveWorkflowName(ctx context.Context, ksvc *servingv1.Service, log logr.Logger) (string, error) {
	namespace := ksvc.Namespace
	name := ksvc.Name

	var sequences flowsv1.SequenceList
	if err := r.List(ctx, &sequences, &client.ListOptions{
		Namespace:     namespace,
		FieldSelector: fields.OneTermEqualSelector("spec.steps.ref.name", name),
	}); err != nil {
		log.Error(err, "Failed to list Sequences")
		return "", err
	}

	var parallels flowsv1.ParallelList
	if err := r.List(ctx, &parallels, &client.ListOptions{
		Namespace:     namespace,
		FieldSelector: fields.OneTermEqualSelector("spec.branches.ref.name", name),
	}); err != nil {
		log.Error(err, "Failed to list Parallels")
		return "", err
	}

	if len(sequences.Items)+len(parallels.Items) > 1 {
		log.Info("Function appears in multiple workflows — possible misconfiguration",
			"sequenceCount", len(sequences.Items),
			"parallelCount", len(parallels.Items),
			"ksvc", name,
		)
	}

	if len(sequences.Items) > 0 {
		return fmt.Sprintf("%s.%s", namespace, sequences.Items[0].Name), nil
	}

	if len(parallels.Items) > 0 {
		return fmt.Sprintf("%s.%s", namespace, parallels.Items[0].Name), nil
	}

	return "", nil
}

func injectEnvVar(container *corev1.Container, name, value string) bool {
	for i, env := range container.Env {
		if env.Name == name {
			if env.Value != value {
				container.Env[i].Value = value
				return true
			}
			return false
		}
	}
	container.Env = append(container.Env, corev1.EnvVar{Name: name, Value: value})
	return true
}

// SetupWithManager sets up the controller with the Manager.
func (r *KsvcWatcherReconciler) SetupWithManager(mgr ctrl.Manager) error {
	if err := mgr.GetFieldIndexer().IndexField(
		context.Background(),
		&flowsv1.Sequence{},
		"spec.steps.ref.name",
		func(rawObj client.Object) []string {
			seq := rawObj.(*flowsv1.Sequence)
			var refs []string
			for _, step := range seq.Spec.Steps {
				if step.Ref != nil {
					refs = append(refs, step.Ref.Name)
				}
			}
			return refs
		},
	); err != nil {
		return fmt.Errorf("failed to index Sequence steps: %w", err)
	}

	if err := mgr.GetFieldIndexer().IndexField(
		context.Background(),
		&flowsv1.Parallel{},
		"spec.branches.ref.name",
		func(rawObj client.Object) []string {
			p := rawObj.(*flowsv1.Parallel)
			var refs []string
			for _, b := range p.Spec.Branches {
				if b.Filter != nil && b.Filter.Ref != nil {
					refs = append(refs, b.Filter.Ref.Name)
				}
				if b.Subscriber.Ref != nil {
					refs = append(refs, b.Subscriber.Ref.Name)
				}
			}
			return refs
		},
	); err != nil {
		return fmt.Errorf("failed to index Parallel branches: %w", err)
	}

	return ctrl.NewControllerManagedBy(mgr).
		For(&servingv1.Service{}). // Watch Knative services
		Watches(
			&storev1alpha1.STOREService{},
			handler.EnqueueRequestsFromMapFunc(func(ctx context.Context, obj client.Object) []reconcile.Request {
				var list servingv1.ServiceList
				if err := r.Client.List(ctx, &list, &client.ListOptions{
					Namespace: obj.GetNamespace(),
				}); err != nil {
					return nil
				}

				var requests []reconcile.Request
				for _, ksvc := range list.Items {
					requests = append(requests, reconcile.Request{
						NamespacedName: types.NamespacedName{
							Name:      ksvc.Name,
							Namespace: ksvc.Namespace,
						},
					})
				}
				return requests
			}),
		).
		Watches(
			&flowsv1.Sequence{},
			handler.EnqueueRequestsFromMapFunc(func(ctx context.Context, obj client.Object) []reconcile.Request {
				sequence := obj.(*flowsv1.Sequence)
				var requests []reconcile.Request
				for _, step := range sequence.Spec.Steps {
					if step.Ref != nil {
						requests = append(requests, reconcile.Request{
							NamespacedName: types.NamespacedName{
								Name:      step.Ref.Name,
								Namespace: sequence.Namespace,
							},
						})
					}
				}
				return requests
			}),
		).
		Watches(
			&flowsv1.Parallel{},
			handler.EnqueueRequestsFromMapFunc(func(ctx context.Context, obj client.Object) []reconcile.Request {
				parallel := obj.(*flowsv1.Parallel)
				var requests []reconcile.Request
				for _, branch := range parallel.Spec.Branches {
					if branch.Filter != nil && branch.Filter.Ref != nil {
						requests = append(requests, reconcile.Request{
							NamespacedName: types.NamespacedName{
								Name:      branch.Filter.Ref.Name,
								Namespace: parallel.Namespace,
							},
						})
					}
					if branch.Subscriber.Ref != nil {
						requests = append(requests, reconcile.Request{
							NamespacedName: types.NamespacedName{
								Name:      branch.Subscriber.Ref.Name,
								Namespace: parallel.Namespace,
							},
						})
					}
				}
				return requests
			}),
		).
		Named("ksvcwatcher").
		Complete(r)
}
