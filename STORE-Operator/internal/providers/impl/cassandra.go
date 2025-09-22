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
	"strings"
)

type CassandraHandler struct{}

func (c *CassandraHandler) Config(ctx context.Context, sp *storev1alpha1.StorageProvider) (map[string]string, error) {
	var log = logf.FromContext(ctx)
	log.Info("Cassandra-Type StorageProvider config creation started")

	var cfg configs.CassandraConfig
	if err := json.Unmarshal(sp.Spec.Provider.Raw, &cfg); err != nil {
		return nil, fmt.Errorf("invalid Cassandra config: %w", err)
	}

	configMap := map[string]string{
		"type":     "cassandra",
		"hosts":    strings.Join(cfg.Hosts, ","),
		"keyspace": cfg.Keyspace,
	}

	if cfg.Port != 0 {
		configMap["port"] = strconv.Itoa(cfg.Port)
	} else {
		configMap["port"] = "9042"
	}

	if cfg.Username != "" {
		configMap["username"] = cfg.Username
	}

	if cfg.Password != "" {
		configMap["password"] = cfg.Password
	}

	if cfg.Consistency != "" {
		configMap["consistency"] = cfg.Consistency
	} else {
		configMap["consistency"] = "QUORUM"
	}

	if cfg.ProtoVersion != 0 {
		configMap["protoVersion"] = strconv.Itoa(cfg.ProtoVersion)
	} else {
		configMap["protoVersion"] = "4"
	}

	if cfg.ConnectTimeout != 0 {
		configMap["connectTimeout"] = strconv.Itoa(cfg.ConnectTimeout)
	} else {
		configMap["connectTimeout"] = "5000"
	}

	if cfg.LocalDatacenter != "" {
		configMap["localDatacenter"] = cfg.LocalDatacenter
	}

	configMap["useSSL"] = strconv.FormatBool(cfg.UseSSL)

	log.Info("Cassandra-Type StorageProvider config creation finished")
	return configMap, nil
}

func (c *CassandraHandler) Handle(ctx context.Context, sp *storev1alpha1.StorageProvider) error {
	var log = logf.FromContext(ctx)
	log.Info("Cassandra-Type StorageProvider handling started")

	var cfg configs.CassandraConfig
	if err := json.Unmarshal(sp.Spec.Provider.Raw, &cfg); err != nil {
		return fmt.Errorf("invalid Cassandra config: %w", err)
	}

	// Nothing to provision here; assume external Cassandra is ready
	log.Info("Cassandra-Type StorageProvider handling finished")
	return nil
}

func init() {
	fmt.Println("Registering Cassandra StorageProvider")
	providers.Register("cassandra", &CassandraHandler{})
}
