package providers

import (
	"context"

	storev1alpha1 "store/api/v1alpha1"
)

type ProviderHandler interface {
	Handle(ctx context.Context, sp *storev1alpha1.StorageProvider) error
	Config(ctx context.Context, sp *storev1alpha1.StorageProvider) (map[string]string, error)
}
