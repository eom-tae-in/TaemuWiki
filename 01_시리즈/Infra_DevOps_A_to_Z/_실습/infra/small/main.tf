# 20~22장에서 쓰는 작은 구성이에요. 자원은 둘, VPC와 서브넷뿐이에요
#region head
terraform {
  required_version = ">= 1.9, < 2.0"
  required_providers {
    aws = { source = "hashicorp/aws", version = "6.75.0" }
  }
}

provider "aws" {
  region = "ap-northeast-2"
}
#endregion head

#region body
variable "name" {
  type    = string
  default = "moduta-dev"
}

data "aws_availability_zones" "here" {
  state = "available"
}

resource "aws_vpc" "main" {
  cidr_block = "10.30.0.0/16"
  tags       = { Name = var.name }
}

resource "aws_subnet" "app" {
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(aws_vpc.main.cidr_block, 8, 1)
  availability_zone = data.aws_availability_zones.here.names[0]
}

output "subnet_id" {
  value = aws_subnet.app.id
}
#endregion body
