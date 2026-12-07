package com.nearer.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class OpenSendHttpServerTest {
    @Test
    fun landingPageRequiresSessionTokenAndListsSharedFile() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-test").toFile()
        val file = File(folder, "lecture.pdf").apply { writeText("sample lecture") }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "lecture", displayName = "Lecture.pdf", file = file)),
            accessToken = "a".repeat(32)
        )
        try {
            val info = server.start()
            val denied = request(info.port, "/")
            assertEquals(403, denied.first)
            val allowed = request(info.port, server.landingPath())
            assertEquals(200, allowed.first)
            assertTrue(String(allowed.second).contains("Lecture.pdf"))
            assertTrue(String(allowed.second).contains("No NeaRer installation is required"))
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    @Test
    fun downloadSupportsByteRangeForResume() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-range").toFile()
        val bytes = "0123456789abcdefghijklmnopqrstuvwxyz".toByteArray()
        val file = File(folder, "sample.bin").apply { writeBytes(bytes) }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "sample", displayName = "sample.bin", file = file)),
            accessToken = "b".repeat(32)
        )
        try {
            val info = server.start()
            val connection = URL("http://127.0.0.1:${info.port}/download/sample?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            connection.setRequestProperty("Range", "bytes=4-10")
            assertEquals(206, connection.responseCode)
            assertEquals("bytes 4-10/${bytes.size}", connection.getHeaderField("Content-Range"))
            assertArrayEquals(bytes.copyOfRange(4, 11), connection.inputStream.use { it.readBytes() })
            connection.disconnect()
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    @Test
    fun suffixRangeReturnsLastBytesAndUnsatisfiableRangeReturns416() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-suffix").toFile()
        val bytes = "abcdefghij".toByteArray()
        val file = File(folder, "sample.bin").apply { writeBytes(bytes) }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "sample", displayName = "sample.bin", file = file)),
            accessToken = "c".repeat(32)
        )
        try {
            val info = server.start()
            val suffix = URL("http://127.0.0.1:${info.port}/download/sample?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            suffix.setRequestProperty("Range", "bytes=-4")
            assertEquals(206, suffix.responseCode)
            assertEquals("bytes 6-9/10", suffix.getHeaderField("Content-Range"))
            assertArrayEquals("ghij".toByteArray(), suffix.inputStream.use { it.readBytes() })
            suffix.disconnect()

            val invalid = URL("http://127.0.0.1:${info.port}/download/sample?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            invalid.setRequestProperty("Range", "bytes=20-30")
            assertEquals(416, invalid.responseCode)
            assertEquals("bytes */10", invalid.getHeaderField("Content-Range"))
            invalid.disconnect()

            val multiple = URL("http://127.0.0.1:${info.port}/download/sample?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            multiple.setRequestProperty("Range", "bytes=0-1,4-5")
            assertEquals(416, multiple.responseCode)
            multiple.disconnect()
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    @Test
    fun headRequestReturnsFileHeadersWithoutBody() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-head").toFile()
        val file = File(folder, "sample.txt").apply { writeText("hello world") }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "head", displayName = "sample.txt", file = file, mimeType = "text/plain")),
            accessToken = "d".repeat(32)
        )
        try {
            val info = server.start()
            val connection = URL("http://127.0.0.1:${info.port}/download/head?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            connection.requestMethod = "HEAD"
            assertEquals(200, connection.responseCode)
            assertEquals("11", connection.getHeaderField("Content-Length"))
            assertEquals("bytes", connection.getHeaderField("Accept-Ranges"))
            assertEquals(0, connection.inputStream.use { it.readBytes().size })
            connection.disconnect()
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    private fun request(port: Int, path: String): Pair<Int, ByteArray> {
        val connection = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        return try {
            val status = connection.responseCode
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            status to (stream?.use { it.readBytes() } ?: ByteArray(0))
        } finally {
            connection.disconnect()
        }
    }

    @Test
    fun unknownFileIdReturns404AndWrongTokenReturns403() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-deny").toFile()
        val file = File(folder, "visible.txt").apply { writeText("visible") }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "known", displayName = "visible.txt", file = file)),
            accessToken = "e".repeat(32)
        )
        try {
            val info = server.start()
            val unknown = URL("http://127.0.0.1:${info.port}/download/not-shared?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            assertEquals(404, unknown.responseCode)
            unknown.disconnect()

            val wrongToken = URL("http://127.0.0.1:${info.port}/download/known?token=${"f".repeat(32)}")
                .openConnection() as HttpURLConnection
            assertEquals(403, wrongToken.responseCode)
            wrongToken.disconnect()
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    @Test
    fun emptyFileCanBeDownloadedWithZeroLengthAndNoRange() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-empty").toFile()
        val file = File(folder, "empty.txt").apply { writeBytes(ByteArray(0)) }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "empty", displayName = "empty.txt", file = file)),
            accessToken = "g".repeat(32)
        )
        try {
            val info = server.start()
            val connection = URL("http://127.0.0.1:${info.port}/download/empty?token=${info.accessToken}")
                .openConnection() as HttpURLConnection
            assertEquals(200, connection.responseCode)
            assertEquals("0", connection.getHeaderField("Content-Length"))
            assertEquals(0, connection.inputStream.use { it.readBytes().size })
            connection.disconnect()
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    @Test
    fun closingServerRevokesPreviouslyValidShareLink() {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-revoke").toFile()
        val file = File(folder, "private.txt").apply { writeText("private") }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "private", displayName = "private.txt", file = file)),
            accessToken = "h".repeat(32)
        )
        val info = server.start()
        val url = URL("http://127.0.0.1:${info.port}/?token=${info.accessToken}")
        try {
            assertEquals(200, (url.openConnection() as HttpURLConnection).responseCode)
            server.close()
            val afterClose = url.openConnection() as HttpURLConnection
            try {
                afterClose.connectTimeout = 1_000
                afterClose.readTimeout = 1_000
                afterClose.responseCode
                throw AssertionError("Closed OpenSend server should not serve the old link.")
            } catch (_: java.io.IOException) {
                // Expected: the listener is closed and the old session URL is dead.
            } finally {
                afterClose.disconnect()
            }
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    @Test
    fun malformedHttpRequestLineIsRejected() {
        withRawServer { info ->
            val response = rawRequest(info.port, "GET /?token=${info.accessToken} HTTP/2\\r\\nHost: localhost\\r\\n\\r\\n")
            assertTrue(response.startsWith("HTTP/1.1 400 Bad Request"))
        }
    }

    @Test
    fun malformedHttpHeaderIsRejected() {
        withRawServer { info ->
            val response = rawRequest(info.port, "GET /?token=${info.accessToken} HTTP/1.1\\r\\nnot-a-header\\r\\n\\r\\n")
            assertTrue(response.startsWith("HTTP/1.1 400 Bad Request"))
        }
    }

    @Test
    fun oversizedHttpHeaderBlockIsRejected() {
        withRawServer { info ->
            val headers = buildString {
                append("Host: localhost\\r\\n")
                repeat(64) { append("X-Test: value\\r\\n") }
                append("\\r\\n")
            }
            val response = rawRequest(info.port, "GET /?token=${info.accessToken} HTTP/1.1\\r\\n$headers")
            assertTrue(response.startsWith("HTTP/1.1 431 Request Header Fields Too Large"))
        }
    }

    @Test
    fun incompleteHttpHeaderBlockIsRejected() {
        withRawServer { info ->
            val response = rawRequest(
                info.port,
                "GET /?token=${info.accessToken} HTTP/1.1\\r\\nHost: localhost\\r\\n",
                finishRequest = true
            )
            assertTrue(response.startsWith("HTTP/1.1 400 Bad Request"))
        }
    }

    private fun withRawServer(block: (OpenSendServerInfo) -> Unit) {
        val folder = kotlin.io.path.createTempDirectory(prefix = "nearer-opensend-raw").toFile()
        val file = File(folder, "sample.txt").apply { writeText("test") }
        val server = OpenSendHttpServer(
            listOf(OpenSendFile(id = "raw-test", displayName = "sample.txt", file = file)),
            accessToken = "z".repeat(32)
        )
        try {
            block(server.start())
        } finally {
            server.close()
            folder.deleteRecursively()
        }
    }

    private fun rawRequest(port: Int, request: String, finishRequest: Boolean = false): String {
        java.net.Socket("127.0.0.1", port).use { socket ->
            socket.soTimeout = 3_000
            socket.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
            socket.getOutputStream().flush()
            if (finishRequest) socket.shutdownOutput()
            return socket.getInputStream().bufferedReader(Charsets.UTF_8).readText()
        }
    }

}
