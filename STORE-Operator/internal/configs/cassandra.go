package configs

type CassandraConfig struct {
	Hosts           []string `json:"hosts"`
	Port            int      `json:"port,omitempty"`
	Keyspace        string   `json:"keyspace"`
	Username        string   `json:"username,omitempty"`
	Password        string   `json:"password,omitempty"`
	Consistency     string   `json:"consistency,omitempty"`
	ProtoVersion    int      `json:"protoVersion,omitempty"`
	ConnectTimeout  int      `json:"connectTimeout,omitempty"`
	UseSSL          bool     `json:"useSSL,omitempty"`
	LocalDatacenter string   `json:"localDatacenter"`
}
