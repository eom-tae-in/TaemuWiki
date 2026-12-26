#region secret
variable "seen" {
  type      = string
  sensitive = true # 화면에서만 가려요
}
variable "once" {
  type      = string
  sensitive = true
  ephemeral = true # 계획 파일에도 적지 않아요
}
resource "aws_ssm_parameter" "plain" {
  name  = "/lab/plain"
  type  = "SecureString"
  value = var.seen # 상태 파일에 그대로 남아요
}
resource "aws_ssm_parameter" "writeonly" {
  name             = "/lab/writeonly"
  type             = "SecureString"
  value_wo         = var.once # 보내기만 하고 적어 두지 않아요
  value_wo_version = 1        # 값을 바꿀 때 이 번호를 올려요
}
#endregion secret
variable "half" {
  type      = string
  sensitive = true
}
resource "aws_ssm_parameter" "half" {
  name             = "/lab/half"
  type             = "SecureString"
  value_wo         = var.half
  value_wo_version = 1
}
