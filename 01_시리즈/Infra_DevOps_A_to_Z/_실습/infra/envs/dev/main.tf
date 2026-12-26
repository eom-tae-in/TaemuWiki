# 연습 환경. 상태의 자리(key)와 값만 달라요
terraform {
  required_version = ">= 1.11, < 2.0"
  required_providers {
    aws = { source = "hashicorp/aws", version = "6.75.0" }
  }
  backend "s3" {
    bucket       = "moduta-tfstate"
    key          = "dev/network/terraform.tfstate"
    region       = "ap-northeast-2"
    use_lockfile = true
  }
}

provider "aws" { region = "ap-northeast-2" }

#region call
module "network" {
  source = "../modules/network"
  env    = "dev"
  cidr   = "10.30.0.0/16"
  zones  = 1
}
#endregion call
