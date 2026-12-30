package cafe

import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.then
import org.http4k.routing.bind
import org.http4k.routing.path
import org.http4k.routing.routes

// region app
val menu: HttpHandler = routes(
    "/menu/{name}" bind GET to { request ->
        Response(OK).body("${request.path("name")} 4500원")
    },
)

val stamp = Filter { next ->
    { request -> next(request).header("X-Cafe", "open") }
}

val cafe: HttpHandler = stamp.then(menu)
// endregion
