package com.nearer.app

import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiDirectTcpTransferCancellationTest {
    @Test
    fun cancellationBeforeSocketAttachmentClosesSocketWhenWorkerFinallyAttachesIt() {
        ServerSocket(0).use { server ->
            val client = Socket("127.0.0.1", server.localPort)
            server.accept().use { accepted ->
                val cancellation = WifiDirectTcpTransferEngine.Cancellation()

                cancellation.cancel()
                cancellation.attach(client)

                assertTrue(cancellation.isCancelled)
                assertTrue(client.isClosed)
                assertTrue(runCatching { cancellation.check() }.exceptionOrNull() is IOException)
            }
        }
    }

    @Test
    fun cancellationAfterSocketAttachmentClosesActiveSocket() {
        ServerSocket(0).use { server ->
            val client = Socket("127.0.0.1", server.localPort)
            server.accept().use {
                val cancellation = WifiDirectTcpTransferEngine.Cancellation()

                cancellation.attach(client)
                cancellation.cancel()

                assertTrue(cancellation.isCancelled)
                assertTrue(client.isClosed)
            }
        }
    }
}
