fun main() {
    val form = OrderForm("데스크톱")
    println(form.submit(Order("라떼", 2)))
    println(form.submit(Order("라떼", 30)))
}
