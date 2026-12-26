terraform {
  required_version = ">= 1.9, < 2.0"
}

variable "steady" {
  type    = number
  default = 10
  validation {
    condition     = var.steady >= 2 && floor(var.steady) == var.steady
    error_message = "steady must be an integer >= 2"
  }
}

locals {
  db_limit    = 200
  reserved    = 32
  other       = 24
  pool        = 12
  surge       = 1
  terminating = 1
  demand      = (var.steady + local.surge + local.terminating) * local.pool
  available   = local.db_limit - local.reserved - local.other
}

resource "terraform_data" "capacity" {
  input = local.demand
  lifecycle {
    precondition {
      condition     = local.demand <= local.available
      error_message = "DB budget exceeded"
    }
  }
}

output "pool_ceiling" {
  value = terraform_data.capacity.output
}
