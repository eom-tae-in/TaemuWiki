resource "aws_db_subnet_group" "main" {
  name       = "moduta"
  subnet_ids = [for s in aws_subnet.data : s.id]
}

#region db
resource "aws_db_instance" "main" {
  identifier                  = "moduta"
  engine                      = "postgres"
  engine_version              = "17"
  instance_class              = "db.m7g.large"
  allocated_storage           = 100
  storage_type                = "gp3"
  storage_encrypted           = true
  db_name                     = "moduta"
  username                    = "moduta"
  manage_master_user_password = true # 비밀번호를 코드에 안 적어요
  multi_az                    = true # 다른 영역에 대기 하나
  backup_retention_period     = 7    # 0이면 되돌릴 지점이 없어요
  deletion_protection         = true
  skip_final_snapshot         = false
  final_snapshot_identifier   = "moduta-final"
  db_subnet_group_name        = aws_db_subnet_group.main.name
  vpc_security_group_ids      = [aws_security_group.db.id]
}
#endregion db
