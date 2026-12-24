package tour

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.rpc.annotations.Rpc
import kotlinx.rpc.krpc.KrpcTransport
import kotlinx.rpc.krpc.KrpcTransportMessage
import kotlinx.rpc.krpc.client.InitializedKrpcClient
import kotlinx.rpc.krpc.rpcClientConfig
import kotlinx.rpc.krpc.rpcServerConfig
import kotlinx.rpc.krpc.serialization.json.json
import kotlinx.rpc.krpc.server.KrpcServer
import kotlinx.rpc.registerService
import kotlinx.rpc.withService
import kotlin.coroutines.CoroutineContext

// region service
@Rpc
interface CafeService {
    suspend fun price(menu: String): Int
    fun orders(): Flow<String>
}

class CafeDesk : CafeService {
    override suspend fun price(menu: String): Int = if (menu == "라떼") 5000 else 4000
    override fun orders(): Flow<String> = flowOf("라떼", "식혜")
}
// endregion

// region wire
class Wire(
    override val coroutineContext: CoroutineContext,
    private val outgoing: Channel<KrpcTransportMessage>,
    private val incoming: Channel<KrpcTransportMessage>,
    private val seen: MutableList<String>,
) : KrpcTransport {
    override suspend fun send(message: KrpcTransportMessage) {
        if (message is KrpcTransportMessage.StringMessage) seen += message.value
        outgoing.send(message)
    }

    override suspend fun receive(): KrpcTransportMessage = incoming.receive()
}
// endregion

private class DeskServer(transport: KrpcTransport) :
    KrpcServer(rpcServerConfig { serialization { json() } }, transport)

private class DeskClient(transport: KrpcTransport) :
    InitializedKrpcClient(rpcClientConfig { serialization { json() } }, transport)

data class CallResult(val price: Int, val orders: List<String>, val messages: List<String>)

fun callOverWire(): CallResult = runBlocking {
    val toServer = Channel<KrpcTransportMessage>()
    val toClient = Channel<KrpcTransportMessage>()
    val seen = mutableListOf<String>()
    val connection = Job(coroutineContext.job)
    val scope = CoroutineScope(coroutineContext + connection)
    val server = DeskServer(Wire(scope.coroutineContext, toClient, toServer, seen))
    server.registerService<CafeService> { CafeDesk() }

    // region call
    val desk = DeskClient(Wire(scope.coroutineContext, toServer, toClient, seen)).withService<CafeService>()
    val price = desk.price("라떼")
    val orders = desk.orders().toList()
    // endregion

    connection.cancel()
    CallResult(price, orders, seen)
}

fun main() {
    val result = callOverWire()
    println("${result.price} ${result.orders}")
    result.messages.forEach(::println)
}
