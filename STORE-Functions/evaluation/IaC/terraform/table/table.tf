terraform {
  required_providers {
    cassandra = {
      source  = "konradotto/cassandra"
      version = "1.0.3"
    }
  }
}

provider "cassandra" {
  username             = "<<redacted>>"
  password             = "<<redacted>>"
  port                 = 9042
  host                 = "cassandra.local"
  system_keyspace_name = "system_auth"
}

resource "cassandra_keyspace" "terraform_keyspace" {
  name                 = "terraform_keyspace"
  replication_strategy = "SimpleStrategy"
  strategy_options = {
    replication_factor = 3
  }
}

resource "cassandra_table" "terraform_table" {
  name     = "terraform_table"
  keyspace = "terraform_keyspace"
  row_keys = ["id"]

  attribute {
    name = "id"
    type = "S"
  }

  attribute {
    name = "col_1"
    type = "S"
  }

  attribute {
    name = "col_2"
    type = "S"
  }

  attribute {
    name = "col_3"
    type = "S"
  }
}