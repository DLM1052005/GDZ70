package com.example.data.db

import android.os.Build
import com.example.data.network.ResilientDnsResolver
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class PgException(
    val sqlState: String,
    override val message: String
) : Exception(message)

data class PgRow(
    private val columns: List<String>,
    private val values: List<String?>
) {
    private val indexMap: Map<String, Int> by lazy {
        columns.mapIndexed { idx, name -> name.lowercase() to idx }.toMap()
    }

    fun getString(column: String): String? {
        val idx = indexMap[column.lowercase()] ?: return null
        return values.getOrNull(idx)
    }

    fun getInt(column: String, default: Int = 0): Int {
        return getString(column)?.trim()?.toIntOrNull() ?: default
    }

    fun getIntOrNull(column: String): Int? {
        return getString(column)?.trim()?.toIntOrNull()
    }

    fun getLongOrNull(column: String): Long? {
        return getString(column)?.trim()?.toLongOrNull()
    }

    fun getDouble(column: String, default: Double = 0.0): Double {
        return getString(column)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: default
    }

    fun getDoubleOrNull(column: String): Double? {
        return getString(column)?.trim()?.replace(',', '.')?.toDoubleOrNull()
    }

    fun getBoolean(column: String, default: Boolean = false): Boolean {
        val raw = getString(column)?.trim()?.lowercase() ?: return default
        return when (raw) {
            "t", "true", "1", "y", "yes" -> true
            "f", "false", "0", "n", "no" -> false
            else -> default
        }
    }
}

data class PgQueryResult(
    val rows: List<PgRow>,
    val affectedRows: Int
)

/**
 * Pure-Kotlin PostgreSQL Wire Protocol v3 client built strictly on Android SDK APIs
 * (Socket, SSLContext, Mac/MessageDigest), avoiding desktop-JVM pgjdbc incompatibilities
 * such as java.lang.management.ManagementFactory or GSSAPI on Android ART.
 */
class PgWireClient(
    private val host: String,
    private val port: Int,
    private val database: String,
    private val user: String,
    private val password: String,
    private val sslRequired: Boolean = true,
    private val connectTimeoutMs: Int = 16_000,
    private val socketTimeoutMs: Int = 40_000
) : AutoCloseable {

    private var socket: Socket? = null
    private lateinit var input: DataInputStream
    private lateinit var output: DataOutputStream
    @Volatile
    private var lastUsedAtMs: Long = System.currentTimeMillis()

    fun isAlive(): Boolean {
        val s = socket ?: return false
        if (System.currentTimeMillis() - lastUsedAtMs > 45_000L) {
            return false
        }
        return s.isConnected && !s.isClosed && !s.isInputShutdown && !s.isOutputShutdown
    }

    fun connect() {
        val addresses = ResilientDnsResolver.resolveHostAddresses(host)
        val targets: List<InetSocketAddress> = if (addresses.isNotEmpty()) {
            addresses.map { InetSocketAddress(it, port) }
        } else {
            listOf(InetSocketAddress(host, port))
        }

        var lastConnErr: Throwable? = null
        var connectedSocket: Socket? = null

        // Pass 1: standard TLS (TLSv1.3 / TLSv1.2). Pass 2 (if TLS handshake resets/stalls): force TLSv1.2.
        val tlsModes = if (sslRequired) listOf(false, true) else listOf(false)
        outer@ for (forceTls12 in tlsModes) {
            for (target in targets) {
                var candidate: Socket? = null
                try {
                    val base = Socket()
                    candidate = base
                    base.connect(target, connectTimeoutMs)
                    base.soTimeout = socketTimeoutMs
                    base.tcpNoDelay = true
                    base.keepAlive = true

                    val activeSocket: Socket = if (sslRequired) {
                        val rawOut = BufferedOutputStream(base.getOutputStream())
                        val sslReq = ByteArrayOutputStream(8)
                        DataOutputStream(sslReq).apply {
                            writeInt(8)
                            writeInt(80877103) // PostgreSQL SSLRequest magic code
                        }
                        rawOut.write(sslReq.toByteArray())
                        rawOut.flush()

                        val resp = base.getInputStream().read()
                        if (resp != 'S'.code) {
                            base.close()
                            throw PgException("08000", "Сервер отклонил защищённое подключение")
                        }

                        val sslSocket = cachedTlsContext.socketFactory
                            .createSocket(base, host, port, true) as SSLSocket
                        if (forceTls12) {
                            val supported = sslSocket.supportedProtocols
                            if ("TLSv1.2" in supported) {
                                sslSocket.enabledProtocols = arrayOf("TLSv1.2")
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            val params = sslSocket.sslParameters
                            params.serverNames = listOf(SNIHostName(host))
                            sslSocket.sslParameters = params
                        }
                        sslSocket.soTimeout = socketTimeoutMs
                        sslSocket.startHandshake()
                        sslSocket
                    } else {
                        base
                    }

                    connectedSocket = activeSocket
                    break@outer
                } catch (t: Throwable) {
                    lastConnErr = t
                    try {
                        candidate?.close()
                    } catch (_: Throwable) {
                    }
                    if (t is PgException && t.sqlState == "08000") {
                        // Server explicitly rejected SSL; no point retrying TLSv1.2
                        break@outer
                    }
                }
            }
        }

        val finalSocket = connectedSocket ?: run {
            ResilientDnsResolver.invalidateHost(host)
            throw (lastConnErr ?: IOException("Не удалось подключиться к $host:$port"))
        }

        socket = finalSocket
        input = DataInputStream(BufferedInputStream(finalSocket.getInputStream(), 65536))
        output = DataOutputStream(BufferedOutputStream(finalSocket.getOutputStream(), 16384))

        sendStartupMessage()
        handleAuthentication()
        lastUsedAtMs = System.currentTimeMillis()
    }

    fun simpleQuery(sql: String) {
        lastUsedAtMs = System.currentTimeMillis()
        val sqlBytes = sql.toByteArray(StandardCharsets.UTF_8)
        val body = ByteArrayOutputStream(sqlBytes.size + 1)
        body.write(sqlBytes)
        body.write(0)
        sendMessage('Q', body.toByteArray())
        output.flush()

        var pendingError: PgException? = null
        while (true) {
            val (type, msgBody) = readBackendMessage()
            when (type) {
                'E' -> pendingError = parseErrorResponse(msgBody)
                'Z' -> break
                // Ignore 'T', 'D', 'C', 'I', 'N', 'S'
            }
        }
        lastUsedAtMs = System.currentTimeMillis()
        pendingError?.let { throw it }
    }

    fun execute(sql: String, params: List<Any?> = emptyList()): PgQueryResult {
        lastUsedAtMs = System.currentTimeMillis()
        // 1. Parse ('P')
        val parseOut = ByteArrayOutputStream()
        val parseDos = DataOutputStream(parseOut)
        parseDos.write(0) // unnamed statement
        writeCString(parseDos, sql)
        parseDos.writeShort(params.size)
        for (p in params) {
            val oid = when (p) {
                null -> 0
                is Short -> 21   // INT2
                is Int -> 23     // INT4
                is Long -> 20    // INT8
                is Float -> 700  // FLOAT4
                is Double -> 701 // FLOAT8 (DOUBLE PRECISION)
                is Boolean -> 16 // BOOL
                else -> 25       // TEXT (implicitly castable to VARCHAR)
            }
            parseDos.writeInt(oid)
        }
        sendMessage('P', parseOut.toByteArray())

        // 2. Bind ('B')
        val bindOut = ByteArrayOutputStream()
        val bindDos = DataOutputStream(bindOut)
        bindDos.write(0) // unnamed portal
        bindDos.write(0) // unnamed statement
        bindDos.writeShort(0) // all params text format
        bindDos.writeShort(params.size)
        for (p in params) {
            if (p == null) {
                bindDos.writeInt(-1)
            } else {
                val str = when (p) {
                    is Boolean -> if (p) "true" else "false"
                    is Double -> if (p.isFinite()) p.toString() else "0.0"
                    is Float -> if (p.isFinite()) p.toString() else "0.0"
                    else -> p.toString()
                }
                val bytes = str.toByteArray(StandardCharsets.UTF_8)
                bindDos.writeInt(bytes.size)
                bindDos.write(bytes)
            }
        }
        bindDos.writeShort(0) // all result columns text format
        sendMessage('B', bindOut.toByteArray())

        // 3. Describe portal ('D')
        val descOut = ByteArrayOutputStream()
        descOut.write('P'.code)
        descOut.write(0)
        sendMessage('D', descOut.toByteArray())

        // 4. Execute ('E')
        val execOut = ByteArrayOutputStream()
        val execDos = DataOutputStream(execOut)
        execDos.write(0) // unnamed portal
        execDos.writeInt(0) // unlimited rows
        sendMessage('E', execOut.toByteArray())

        // 5. Sync ('S')
        sendMessage('S', ByteArray(0))
        output.flush()

        var columns: List<String> = emptyList()
        val rows = mutableListOf<PgRow>()
        var affectedRows = 0
        var pendingError: PgException? = null

        while (true) {
            val (type, msgBody) = readBackendMessage()
            when (type) {
                'T' -> columns = parseRowDescription(msgBody)
                'D' -> {
                    val rowValues = parseDataRow(msgBody)
                    rows.add(PgRow(columns, rowValues))
                }
                'C' -> {
                    val tag = readCString(DataInputStream(ByteArrayInputStream(msgBody)))
                    val lastToken = tag.trim().split(' ').lastOrNull()
                    affectedRows = lastToken?.toIntOrNull() ?: affectedRows
                }
                'E' -> pendingError = parseErrorResponse(msgBody)
                'Z' -> break
                // '1' ParseComplete, '2' BindComplete, 'n' NoData, 'N' Notice, 'S' ParameterStatus
            }
        }

        lastUsedAtMs = System.currentTimeMillis()
        pendingError?.let { throw it }
        return PgQueryResult(rows = rows, affectedRows = affectedRows)
    }

    private fun sendStartupMessage() {
        val body = ByteArrayOutputStream()
        val dos = DataOutputStream(body)
        dos.writeInt(196608) // Protocol 3.0
        writeCString(dos, "user")
        writeCString(dos, user)
        writeCString(dos, "database")
        writeCString(dos, database)
        writeCString(dos, "client_encoding")
        writeCString(dos, "UTF8")
        dos.write(0)

        val payload = body.toByteArray()
        output.writeInt(4 + payload.size)
        output.write(payload)
        output.flush()
    }

    private fun handleAuthentication() {
        var scramSession: ScramSession? = null
        var pendingError: PgException? = null

        while (true) {
            val (type, msgBody) = readBackendMessage()
            when (type) {
                'R' -> {
                    val dis = DataInputStream(ByteArrayInputStream(msgBody))
                    val authCode = dis.readInt()
                    when (authCode) {
                        0 -> {
                            // AuthenticationOk -> continue until ReadyForQuery ('Z')
                        }
                        3 -> {
                            // AuthenticationCleartextPassword
                            val pwOut = ByteArrayOutputStream()
                            val pwDos = DataOutputStream(pwOut)
                            writeCString(pwDos, password)
                            sendMessage('p', pwOut.toByteArray())
                            output.flush()
                        }
                        5 -> {
                            // AuthenticationMD5Password
                            val salt = ByteArray(4)
                            dis.readFully(salt)
                            val md5Hash = computePostgresMd5(user, password, salt)
                            val pwOut = ByteArrayOutputStream()
                            val pwDos = DataOutputStream(pwOut)
                            writeCString(pwDos, md5Hash)
                            sendMessage('p', pwOut.toByteArray())
                            output.flush()
                        }
                        10 -> {
                            // AuthenticationSASL
                            val mechanisms = mutableListOf<String>()
                            while (dis.available() > 0) {
                                val mech = readCString(dis)
                                if (mech.isEmpty()) break
                                mechanisms.add(mech)
                            }
                            if (!mechanisms.contains("SCRAM-SHA-256")) {
                                throw PgException("28000", "Неподдерживаемый метод SASL: $mechanisms")
                            }
                            val session = ScramSession(password)
                            scramSession = session
                            val clientFirst = session.buildClientFirstMessage()
                            val clientFirstBytes = clientFirst.toByteArray(StandardCharsets.UTF_8)

                            val saslOut = ByteArrayOutputStream()
                            val saslDos = DataOutputStream(saslOut)
                            writeCString(saslDos, "SCRAM-SHA-256")
                            saslDos.writeInt(clientFirstBytes.size)
                            saslDos.write(clientFirstBytes)
                            sendMessage('p', saslOut.toByteArray())
                            output.flush()
                        }
                        11 -> {
                            // AuthenticationSASLContinue
                            val remaining = ByteArray(msgBody.size - 4)
                            dis.readFully(remaining)
                            val serverFirst = String(remaining, StandardCharsets.UTF_8)
                            val session = scramSession
                                ?: throw PgException("28000", "Неожиданное сообщение SASLContinue")
                            val clientFinal = session.handleServerFirstMessage(serverFirst)
                            sendMessage('p', clientFinal.toByteArray(StandardCharsets.UTF_8))
                            output.flush()
                        }
                        12 -> {
                            // AuthenticationSASLFinal
                            val remaining = ByteArray(msgBody.size - 4)
                            dis.readFully(remaining)
                            val serverFinal = String(remaining, StandardCharsets.UTF_8)
                            scramSession?.verifyServerFinalMessage(serverFinal)
                                ?: throw PgException("28000", "Неожиданное сообщение SASLFinal")
                        }
                        else -> throw PgException("28000", "Неподдерживаемый способ авторизации на сервере: $authCode")
                    }
                }
                'E' -> {
                    pendingError = parseErrorResponse(msgBody)
                    // During startup, server closes right after ErrorResponse (no 'Z')
                    throw pendingError
                }
                'Z' -> break
                // Ignore 'K' (BackendKeyData), 'S' (ParameterStatus), 'N' (Notice)
            }
        }
        pendingError?.let { throw it }
    }

    private fun sendMessage(type: Char, body: ByteArray) {
        output.writeByte(type.code)
        output.writeInt(4 + body.size)
        if (body.isNotEmpty()) {
            output.write(body)
        }
    }

    private fun readBackendMessage(): Pair<Char, ByteArray> {
        val typeByte = input.read()
        if (typeByte == -1) throw EOFException("Соединение с сервером закрыто")
        val length = input.readInt()
        if (length < 4) throw PgException("08P01", "Некорректный ответ сервера: $length")
        val body = ByteArray(length - 4)
        if (body.isNotEmpty()) {
            input.readFully(body)
        }
        return typeByte.toChar() to body
    }

    private fun parseRowDescription(body: ByteArray): List<String> {
        val dis = DataInputStream(ByteArrayInputStream(body))
        val colCount = dis.readShort().toInt()
        val names = ArrayList<String>(colCount)
        for (i in 0 until colCount) {
            names.add(readCString(dis))
            dis.skipBytes(18) // tableOid(4) + colAttr(2) + typeOid(4) + typeLen(2) + typeMod(4) + format(2)
        }
        return names
    }

    private fun parseDataRow(body: ByteArray): List<String?> {
        val dis = DataInputStream(ByteArrayInputStream(body))
        val colCount = dis.readShort().toInt()
        val row = ArrayList<String?>(colCount)
        for (i in 0 until colCount) {
            val len = dis.readInt()
            if (len == -1) {
                row.add(null)
            } else {
                val bytes = ByteArray(len)
                dis.readFully(bytes)
                row.add(String(bytes, StandardCharsets.UTF_8))
            }
        }
        return row
    }

    private fun parseErrorResponse(body: ByteArray): PgException {
        val dis = DataInputStream(ByteArrayInputStream(body))
        var code = "XX000"
        var message = "Неизвестная ошибка сервера"
        while (dis.available() > 0) {
            val fieldType = dis.readByte().toInt().toChar()
            if (fieldType == '\u0000') break
            val value = readCString(dis)
            when (fieldType) {
                'C' -> code = value
                'M' -> message = value
            }
        }
        return PgException(code, message)
    }

    private fun writeCString(dos: DataOutputStream, text: String) {
        dos.write(text.toByteArray(StandardCharsets.UTF_8))
        dos.write(0)
    }

    private fun readCString(dis: DataInputStream): String {
        val baos = ByteArrayOutputStream()
        while (true) {
            val b = dis.read()
            if (b <= 0) break
            baos.write(b)
        }
        return String(baos.toByteArray(), StandardCharsets.UTF_8)
    }

    override fun close() {
        try {
            if (::output.isInitialized) {
                sendMessage('X', ByteArray(0)) // Terminate
                output.flush()
            }
        } catch (_: Throwable) {
        }
        try {
            socket?.close()
        } catch (_: Throwable) {
        }
        socket = null
    }

    companion object {
        private val cachedTlsContext: SSLContext by lazy { createRequireTlsContext() }

        private fun createRequireTlsContext(): SSLContext {
            // Matches PostgreSQL sslmode=require: encrypts traffic via TLS without rejecting
            // cloud providers using a private Project CA (like Aiven) when ca.pem isn't bundled.
            val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            })
            return SSLContext.getInstance("TLS").apply {
                init(null, trustAll, SecureRandom())
            }
        }

        internal fun computePostgresMd5(user: String, password: String, salt: ByteArray): String {
            val md5 = MessageDigest.getInstance("MD5")
            val first = md5.digest((password + user).toByteArray(StandardCharsets.UTF_8))
            val firstHex = first.joinToString("") { "%02x".format(it) }
            md5.reset()
            md5.update(firstHex.toByteArray(StandardCharsets.UTF_8))
            md5.update(salt)
            val second = md5.digest()
            return "md5" + second.joinToString("") { "%02x".format(it) }
        }
    }
}

internal class ScramSession(
    private val password: String,
    private val username: String = "",
    fixedClientNonce: String? = null
) {
    private val clientNonce: String = fixedClientNonce ?: generateNonce()
    private val escapedUser: String = username.replace("=", "=3D").replace(",", "=2C")
    private val clientFirstMessageBare = "n=$escapedUser,r=$clientNonce"
    private var expectedServerSignatureBase64: String? = null

    fun buildClientFirstMessage(): String = "n,,$clientFirstMessageBare"

    fun handleServerFirstMessage(serverFirstMessage: String): String {
        val attrs = parseAttributes(serverFirstMessage)
        val serverNonce = attrs["r"] ?: throw PgException("28000", "SCRAM: отсутствует nonce сервера")
        if (!serverNonce.startsWith(clientNonce)) {
            throw PgException("28000", "SCRAM: несовпадение nonce сервера")
        }
        val saltBase64 = attrs["s"] ?: throw PgException("28000", "SCRAM: отсутствует соль")
        val iterations = attrs["i"]?.toIntOrNull()
            ?: throw PgException("28000", "SCRAM: некорректное число итераций")

        val salt = Base64.getDecoder().decode(saltBase64)
        val saltedPassword = pbkdf2HmacSha256(
            password.toByteArray(StandardCharsets.UTF_8),
            salt,
            iterations
        )

        val clientKey = hmacSha256(saltedPassword, "Client Key".toByteArray(StandardCharsets.UTF_8))
        val storedKey = sha256(clientKey)
        val clientFinalWithoutProof = "c=biws,r=$serverNonce"
        val authMessage = "$clientFirstMessageBare,$serverFirstMessage,$clientFinalWithoutProof"
        val authBytes = authMessage.toByteArray(StandardCharsets.UTF_8)

        val clientSignature = hmacSha256(storedKey, authBytes)
        val clientProof = ByteArray(clientKey.size) { i ->
            (clientKey[i].toInt() xor clientSignature[i].toInt()).toByte()
        }

        val serverKey = hmacSha256(saltedPassword, "Server Key".toByteArray(StandardCharsets.UTF_8))
        val serverSignature = hmacSha256(serverKey, authBytes)
        expectedServerSignatureBase64 = Base64.getEncoder().encodeToString(serverSignature)

        val proofBase64 = Base64.getEncoder().encodeToString(clientProof)
        return "$clientFinalWithoutProof,p=$proofBase64"
    }

    fun verifyServerFinalMessage(serverFinalMessage: String) {
        val attrs = parseAttributes(serverFinalMessage)
        val serverErr = attrs["e"]
        if (serverErr != null) {
            throw PgException("28000", "Ошибка аутентификации SCRAM: $serverErr")
        }
        val receivedV = attrs["v"] ?: throw PgException("28000", "SCRAM: отсутствует подпись сервера")
        if (receivedV != expectedServerSignatureBase64) {
            throw PgException("28000", "SCRAM: неверная подпись сервера")
        }
    }

    companion object {
        private fun generateNonce(): String {
            val bytes = ByteArray(18)
            SecureRandom().nextBytes(bytes)
            return Base64.getEncoder().encodeToString(bytes)
        }

        internal fun parseAttributes(message: String): Map<String, String> {
            val map = mutableMapOf<String, String>()
            for (part in message.split(',')) {
                val eq = part.indexOf('=')
                if (eq > 0) {
                    map[part.substring(0, eq)] = part.substring(eq + 1)
                }
            }
            return map
        }

        internal fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(password, "HmacSHA256"))
            mac.update(salt)
            mac.update(byteArrayOf(0, 0, 0, 1))
            var u = mac.doFinal()
            val out = u.copyOf()
            for (i in 2..iterations) {
                u = mac.doFinal(u)
                for (j in out.indices) {
                    out[j] = (out[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            return out
        }

        internal fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key, "HmacSHA256"))
            return mac.doFinal(data)
        }

        internal fun sha256(data: ByteArray): ByteArray {
            return MessageDigest.getInstance("SHA-256").digest(data)
        }
    }
}
