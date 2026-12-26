# 21장: 세 걸음 가운데 둘째가 실패하는 구성이에요. 내 컴퓨터에서만 돌아요
#region steps
variable "broken" {
  type    = bool
  default = true
}

resource "terraform_data" "network" {
  provisioner "local-exec" { command = "echo network > made.txt" }
}

resource "terraform_data" "database" {
  depends_on = [terraform_data.network]
  provisioner "local-exec" { command = var.broken ? "exit 3" : "echo database >> made.txt" }
}

resource "terraform_data" "entry" {
  depends_on = [terraform_data.database]
  provisioner "local-exec" { command = "echo entry >> made.txt" }
}
#endregion steps
