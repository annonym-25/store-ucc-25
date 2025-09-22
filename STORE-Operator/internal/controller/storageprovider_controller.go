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
	"store/internal/providers"
	//init in the implementations need to be called to populate the registry
	_ "store/internal/providers/impl"
	"k8s.io/apimachinery/pkg/runtime"
	ctrl "sigs.k8s.io/controller-runtime"
	"sigs.k8s.io/controller-runtime/pkg/client"
	logf "sigs.k8s.io/controller-runtime/pkg/log"

	storev1alpha1 "store/api/v1alpha1"
)

// StorageProviderReconciler reconciles a StorageProvider object
type StorageProviderReconciler struct {
	client.Client
	Scheme *runtime.Scheme
}

// +kubebuilder:rbac:groups=store,resources=storageproviders,verbs=get;list;watch;create;update;patch;delete
// +kubebuilder:rbac:groups=store,resources=storageproviders/status,verbs=get;update;patch
// +kubebuilder:rbac:groups=store,resources=storageproviders/finalizers,verbs=update

func (r *StorageProviderReconciler) Reconcile(ctx context.Context, req ctrl.Request) (ctrl.Result, error) {
	log := logf.FromContext(ctx)

	var provider storev1alpha1.StorageProvider
	if err := r.Get(ctx, req.NamespacedName, &provider); err != nil {
		return ctrl.Result{}, client.IgnoreNotFound(err)
	}

	handler, err := providers.Get(provider.Spec.Type)
	if err != nil {
		log.Error(err, "Failed to fetch Handler", "type", provider.Spec.Type)
		return ctrl.Result{}, err
	}

	if err := handler.Handle(ctx, &provider); err != nil {
		log.Error(err, "Failed during execution of Handler", "type", provider.Spec.Type)
		return ctrl.Result{}, err
	}

	provider.Status.Ready = true
	if err := r.Status().Update(ctx, &provider); err != nil {
		log.Error(err, "Failed to update status to ready", "type", provider.Spec.Type)
		return ctrl.Result{}, err
	}

	return ctrl.Result{}, nil
}

// SetupWithManager sets up the controller with the Manager.
func (r *StorageProviderReconciler) SetupWithManager(mgr ctrl.Manager) error {
	return ctrl.NewControllerManagedBy(mgr).
		For(&storev1alpha1.StorageProvider{}).
		Named("storageprovider").
		Complete(r)
}
