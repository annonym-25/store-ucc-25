package impl

import (
	"context"
	"encoding/json"
	storev1alpha1 "store/api/v1alpha1"
	"store/internal/configs"
	"store/internal/providers"
	"fmt"
	logf "sigs.k8s.io/controller-runtime/pkg/log"
	"strconv"
)

type MinioHandler struct{}

func (m *MinioHandler) Config(ctx context.Context, sp *storev1alpha1.StorageProvider) (map[string]string, error) {
	var log = logf.FromContext(ctx)
	log.Info("Minio-Type StorageProvider config creation started")
	var cfg configs.MinioConfig
	if err := json.Unmarshal(sp.Spec.Provider.Raw, &cfg); err != nil {
		return nil, fmt.Errorf("invalid Minio config: %w", err)
	}
	configMap := map[string]string{
		"type":      "minio",
		"endpoint":  cfg.Endpoint,
		"accessKey": cfg.AccessKey,
		"secretKey": cfg.SecretKey,
		"useSSL":    strconv.FormatBool(cfg.UseSSL),
	}

	log.Info("Minio-Type StorageProvider config creation finished")
	return configMap, nil
}

func (m *MinioHandler) Handle(ctx context.Context, sp *storev1alpha1.StorageProvider) error {
	var log = logf.FromContext(ctx)
	log.Info("Minio-Type StorageProvider handling started")
	var cfg configs.MinioConfig
	if err := json.Unmarshal(sp.Spec.Provider.Raw, &cfg); err != nil {
		return fmt.Errorf("invalid Minio config: %w", err)
	}
	//Nothing to do here except check for conformity since nothing needs to be provisioned for an existing minio instance
	log.Info("Minio-Type StorageProvider handling finished")
	return nil
}

func init() {
	fmt.Println("Registering Minio StorageProvider")
	providers.Register("minio", &MinioHandler{})
}
