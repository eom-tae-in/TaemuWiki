# 22장: 상태를 S3에 두고 잠금을 켠 구성이에요
#region backend
terraform {
  required_version = ">= 1.11, < 2.0"
  backend "s3" {
    bucket       = "moduta-tfstate"
    key          = "dev/network/terraform.tfstate" # 환경과 팀마다 다른 자리
    region       = "ap-northeast-2"
    encrypt      = true
    use_lockfile = true # 같은 자리에 .tflock을 만들어 잠가요
  }
}
#endregion backend

variable "owner" { type = string }
variable "slow" {
  type    = number
  default = 0
}

resource "terraform_data" "note" {
  input            = var.owner
  triggers_replace = var.owner
  provisioner "local-exec" { command = "sleep ${var.slow}" }
}
