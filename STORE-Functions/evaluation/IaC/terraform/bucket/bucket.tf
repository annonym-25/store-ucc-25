terraform {
  required_providers {
    minio = {
      source  = "aminueza/minio"
      version = ">= 3.6.3"
    }
  }
}

provider "minio" {
  minio_server   = "minio-api.local:443"
  minio_user     = "<<redacted>>"
  minio_password = "<<redacted>>"
  minio_ssl      = true
}

resource "minio_s3_bucket" "terraform-bucket" {
  bucket = "terraform-bucket"
  acl    = "public"
}