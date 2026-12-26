# 23장: 앱의 Deployment까지 Terraform이 맡으면 무슨 일이 생기는지 보는 구성이에요
terraform {
  required_providers {
    kubernetes = { source = "hashicorp/kubernetes", version = "3.6.0" }
  }
}

provider "kubernetes" {} # 실습 전용 KUBE_CONFIG_PATH만 써요

variable "ns" { type = string }
variable "image" { type = string }

#region deploy
resource "kubernetes_deployment_v1" "ride" {
  metadata {
    name      = "ride"
    namespace = var.ns
  }
  spec {
    replicas = 2 # Terraform이 2라고 말해요
    selector { match_labels = { app = "ride" } }
    template {
      metadata { labels = { app = "ride" } }
      spec {
        container {
          name    = "app"
          image   = var.image
          command = ["sleep", "3600"]
        }
      }
    }
  }
  #hook
}
#endregion deploy
