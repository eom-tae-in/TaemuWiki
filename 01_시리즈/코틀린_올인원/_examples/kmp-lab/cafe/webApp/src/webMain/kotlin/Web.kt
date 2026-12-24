fun main() {
    val form = OrderForm("웹")
    println(form.submit(Order("라떼", 2)))
    println(form.submit(Order("라떼", 30)))
}
