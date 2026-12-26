# 63장의 AWS 설계: 네트워크(infra/aws)가 만든 사설 서브넷에 EKS를 놓아요. 앱과 배포 설정은 여기 없어요. Argo CD의 것이에요
terraform {
  required_version = ">= 1.9, < 2.0"
  required_providers {
    aws = { source = "hashicorp/aws", version = "6.75.0" }
  }
}

provider "aws" {
  region = "ap-northeast-2"
  default_tags { tags = { project = "moduta", owner = "platform" } }
}

variable "subnets" {
  description = "사설 서브넷의 id. 서로 다른 영역으로 둘 이상"
  type        = list(string)
  validation {
    condition     = length(var.subnets) >= 2
    error_message = "영역 하나가 꺼져도 되려면 둘 이상이어야 해요."
  }
}
variable "admin_role_arn" {
  description = "클러스터를 고칠 수 있는 IAM 역할. 사람마다가 아니라 역할 하나예요"
  type        = string
}

#region cluster
resource "aws_eks_cluster" "main" {
  name     = "moduta"
  version  = "1.35"
  role_arn = aws_iam_role.cluster.arn
  access_config {
    authentication_mode                         = "API"
    bootstrap_cluster_creator_admin_permissions = false # 만든 사람이 몰래 관리자가 되지 않게
  }
  upgrade_policy { support_type = "STANDARD" } # 연장 지원의 비싼 값으로 저절로 안 넘어가요
  vpc_config {
    subnet_ids              = var.subnets
    endpoint_private_access = true
    endpoint_public_access  = false # API 서버는 안에서만
  }
  depends_on = [aws_iam_role_policy_attachment.cluster]
}
#endregion cluster

#region nodes
locals {
  groups = {
    platform = { type = "m7i.large", min = 2, max = 5, taint = false }
    ai       = { type = "m7i.large", min = 0, max = 4, taint = true } # AI가 몰려도 대여의 자리를 안 뺏어요
  }
}

resource "aws_eks_node_group" "each" {
  for_each        = local.groups
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = each.key
  node_role_arn   = aws_iam_role.node.arn
  subnet_ids      = var.subnets
  instance_types  = [each.value.type]
  labels          = { "moduta/group" = each.key }
  scaling_config {
    min_size     = each.value.min
    desired_size = each.value.min
    max_size     = each.value.max
  }
  update_config { max_unavailable = 1 }
  dynamic "taint" {
    for_each = each.value.taint ? [1] : []
    content {
      key    = "moduta/group"
      value  = each.key
      effect = "NO_SCHEDULE"
    }
  }
  lifecycle { ignore_changes = [scaling_config[0].desired_size] } # 노드의 수는 오토스케일러의 것
  depends_on = [aws_iam_role_policy_attachment.node]
}
#endregion nodes

data "aws_iam_policy_document" "who" {
  for_each = { cluster = "eks.amazonaws.com", node = "ec2.amazonaws.com", pod = "pods.eks.amazonaws.com" }
  statement {
    actions = each.key == "pod" ? ["sts:AssumeRole", "sts:TagSession"] : ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = [each.value]
    }
  }
}
resource "aws_iam_role" "cluster" {
  name               = "moduta-cluster"
  assume_role_policy = data.aws_iam_policy_document.who["cluster"].json
}
resource "aws_iam_role" "node" {
  name               = "moduta-node"
  assume_role_policy = data.aws_iam_policy_document.who["node"].json
}
resource "aws_iam_role_policy_attachment" "cluster" {
  role       = aws_iam_role.cluster.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonEKSClusterPolicy"
}
resource "aws_iam_role_policy_attachment" "node" { # 노드는 이미지를 받기만 해요
  for_each   = toset(["AmazonEKSWorkerNodePolicy", "AmazonEKS_CNI_Policy", "AmazonEC2ContainerRegistryPullOnly"])
  role       = aws_iam_role.node.name
  policy_arn = "arn:aws:iam::aws:policy/${each.key}"
}

#region pod
resource "aws_iam_role" "secrets" { # 비밀을 읽는 역할. 노드가 아니라 이 Pod에만 줘요
  name               = "moduta-secrets"
  assume_role_policy = data.aws_iam_policy_document.who["pod"].json
}
resource "aws_iam_role_policy" "secrets" {
  role = aws_iam_role.secrets.name
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = ["secretsmanager:GetSecretValue", "secretsmanager:DescribeSecret"]
      Resource = "arn:aws:secretsmanager:ap-northeast-2:*:secret:moduta/prod/*"
    }]
  })
}
resource "aws_eks_pod_identity_association" "secrets" {
  cluster_name    = aws_eks_cluster.main.name
  namespace       = "external-secrets"
  service_account = "external-secrets"
  role_arn        = aws_iam_role.secrets.arn
}
#endregion pod
output "cluster" { value = aws_eks_cluster.main.name }
