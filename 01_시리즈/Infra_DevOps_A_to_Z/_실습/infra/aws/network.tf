#region plan
locals {
  zones = { a = 0, c = 1 } # 이름표와 순서
  vpc   = "10.20.0.0/16"
  # 공개는 /24, 사설은 넉넉하게 /20, 데이터는 /24
  public  = { for z, i in local.zones : z => cidrsubnet(local.vpc, 8, i) }
  private = { for z, i in local.zones : z => cidrsubnet(local.vpc, 4, i + 1) }
  data    = { for z, i in local.zones : z => cidrsubnet(local.vpc, 8, i + 240) }
}
#endregion plan

resource "aws_vpc" "main" {
  cidr_block           = local.vpc
  enable_dns_hostnames = true
  tags                 = { Name = "moduta" }
}

#region subnets
resource "aws_subnet" "public" {
  for_each          = local.public
  vpc_id            = aws_vpc.main.id
  cidr_block        = each.value
  availability_zone = "ap-northeast-2${each.key}"
  tags              = { Name = "public-${each.key}" }
}
#endregion subnets

resource "aws_subnet" "private" {
  for_each          = local.private
  vpc_id            = aws_vpc.main.id
  cidr_block        = each.value
  availability_zone = "ap-northeast-2${each.key}"
  tags              = { Name = "private-${each.key}" }
}

resource "aws_subnet" "data" {
  for_each          = local.data
  vpc_id            = aws_vpc.main.id
  cidr_block        = each.value
  availability_zone = "ap-northeast-2${each.key}"
  tags              = { Name = "data-${each.key}" }
}

resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "moduta" }
}

resource "aws_eip" "nat" {
  for_each = local.zones
  domain   = "vpc"
}

#region routes
resource "aws_nat_gateway" "main" { # 공개 서브넷에 놓아요
  for_each      = local.zones
  allocation_id = aws_eip.nat[each.key].id
  subnet_id     = aws_subnet.public[each.key].id
  depends_on    = [aws_internet_gateway.main]
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id
  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id # 공개로 만드는 한 줄
  }
  tags = { Name = "public" }
}

resource "aws_route_table" "private" {
  for_each = local.zones
  vpc_id   = aws_vpc.main.id
  route {
    cidr_block     = "0.0.0.0/0"
    nat_gateway_id = aws_nat_gateway.main[each.key].id # 같은 영역의 NAT로
  }
  tags = { Name = "private-${each.key}" }
}
#endregion routes

resource "aws_route_table" "data" { # 밖으로 나가는 길이 없어요
  vpc_id = aws_vpc.main.id
  tags   = { Name = "data" }
}

resource "aws_route_table_association" "public" {
  for_each       = local.zones
  subnet_id      = aws_subnet.public[each.key].id
  route_table_id = aws_route_table.public.id
}

resource "aws_route_table_association" "private" {
  for_each       = local.zones
  subnet_id      = aws_subnet.private[each.key].id
  route_table_id = aws_route_table.private[each.key].id
}

resource "aws_route_table_association" "data" {
  for_each       = local.zones
  subnet_id      = aws_subnet.data[each.key].id
  route_table_id = aws_route_table.data.id
}

resource "aws_vpc_endpoint" "s3" { # S3는 NAT를 거치지 않아요
  vpc_id          = aws_vpc.main.id
  service_name    = "com.amazonaws.ap-northeast-2.s3"
  route_table_ids = [for t in aws_route_table.private : t.id]
}
