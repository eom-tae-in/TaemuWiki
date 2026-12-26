# 환경마다 다시 쓰는 부품이에요. 값만 바꿔 불러요
variable "env" { type = string }
variable "cidr" { type = string }
variable "zones" { type = number }

data "aws_availability_zones" "here" { state = "available" }

resource "aws_vpc" "main" {
  cidr_block = var.cidr
  tags       = { Name = "moduta-${var.env}", Env = var.env }
}

resource "aws_subnet" "app" {
  count             = var.zones
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(var.cidr, 8, count.index)
  availability_zone = data.aws_availability_zones.here.names[count.index]
}

output "subnet_ids" { value = aws_subnet.app[*].id }
