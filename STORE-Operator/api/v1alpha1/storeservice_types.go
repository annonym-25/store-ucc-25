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

package v1alpha1

import (
	corev1 "k8s.io/api/core/v1"
	metav1 "k8s.io/apimachinery/pkg/apis/meta/v1"
)

// EDIT THIS FILE!  THIS IS SCAFFOLDING FOR YOU TO OWN!
// NOTE: json tags are required.  Any new fields you add must have json tags for the fields to be serialized.

// STOREServiceSpec defines the desired state of STOREService.

type STOREServiceSpec struct {
	Image               string                        `json:"image"`
	Port                int32                         `json:"port"`
	ServiceType         string                        `json:"serviceType"` // ClusterIP, NodePort, LoadBalancer
	StorageProviderRefs []corev1.LocalObjectReference `json:"storageProviderRefs,omitempty"`
	RedisSidecar        *RedisSidecarSpec             `json:"redisSidecar,omitempty"`
}

type RedisSidecarSpec struct {
	Image          string   `json:"image,omitempty"`
	Persistent     bool     `json:"persistent,omitempty"`
	MemoryLimit    string   `json:"memoryLimit,omitempty"`
	CPURequest     string   `json:"cpuRequest,omitempty"`
	AdditionalArgs []string `json:"additionalArgs,omitempty"`
}

// STOREServiceStatus defines the observed state of STOREService.
type STOREServiceStatus struct {
	Address string `json:"address,omitempty"`
}

// +kubebuilder:object:root=true
// +kubebuilder:subresource:status

// STOREService is the Schema for the storeservices API.
type STOREService struct {
	metav1.TypeMeta   `json:",inline"`
	metav1.ObjectMeta `json:"metadata,omitempty"`

	Spec   STOREServiceSpec   `json:"spec,omitempty"`
	Status STOREServiceStatus `json:"status,omitempty"`
}

// +kubebuilder:object:root=true

// STOREServiceList contains a list of STOREService.
type STOREServiceList struct {
	metav1.TypeMeta `json:",inline"`
	metav1.ListMeta `json:"metadata,omitempty"`
	Items           []STOREService `json:"items"`
}

func init() {
	SchemeBuilder.Register(&STOREService{}, &STOREServiceList{})
}
