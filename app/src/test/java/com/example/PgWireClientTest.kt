package com.example

import com.example.data.db.PgWireClient
import com.example.data.db.ScramSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread

class PgWireClientTest {

    @Test
    fun `scram sha256 matches RFC 7677 official test vector`() {
        val session = ScramSession(
            password = "pencil",
            username = "user",
            fixedClientNonce = "rOprNGfwEbeRWgbNEkqO"
        )
        assertEquals("n,,n=user,r=rOprNGfwEbeRWgbNEkqO", session.buildClientFirstMessage())

        val serverFirst =
            "r=rOprNGfwEbeRWgbNEkqO%hvYDpWUa2RaTCAfuxFIlj)hNlF\$k0,s=W22ZaJ0SNY7soEsUEjb6gQ==,i=4096"
        val clientFinal = session.handleServerFirstMessage(serverFirst)
        assertEquals(
            "c=biws,r=rOprNGfwEbeRWgbNEkqO%hvYDpWUa2RaTCAfuxFIlj)hNlF\$k0,p=dHzbZapWIk4jUhN+Ute9ytag9zjfMHgsqmmiz7AndVQ=",
            clientFinal
        )

        // RFC 7677 official server-final signature
        session.verifyServerFinalMessage("v=6rriTRBi23WpRR/wtup+mMhUZUn/dB5nLTJRsjl95G4=")
    }

    @Test
    fun `pg wire client handles scram auth and parameterized query round trip`() {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val serverThread = thread(start = true) {
            server.use { ss ->
                ss.accept().use { sock ->
                    val dis = DataInputStream(sock.getInputStream())
                    val dos = DataOutputStream(sock.getOutputStream())

                    // 1. Read StartupMessage
                    val startupLen = dis.readInt()
                    val startupBody = ByteArray(startupLen - 4)
                    dis.readFully(startupBody)

                    // 2. Send AuthenticationSASL (10)
                    writeBackendMsg(dos, 'R') {
                        writeInt(10)
                        write("SCRAM-SHA-256\u0000\u0000".toByteArray(StandardCharsets.UTF_8))
                    }

                    // 3. Read SASLInitialResponse ('p')
                    assertEquals('p'.code, dis.read())
                    val pLen = dis.readInt()
                    val pBody = ByteArray(pLen - 4)
                    dis.readFully(pBody)
                    val pStr = String(pBody, StandardCharsets.UTF_8)
                    val clientNonce = pStr.substringAfter("r=")

                    // 4. Send AuthenticationSASLContinue (11) with RFC 7677 server-first reusing clientNonce
                    val saltB64 = "W22ZaJ0SNY7soEsUEjb6gQ=="
                    val serverFirst = "r=${clientNonce}SrvNonce,s=$saltB64,i=4096"
                    writeBackendMsg(dos, 'R') {
                        writeInt(11)
                        write(serverFirst.toByteArray(StandardCharsets.UTF_8))
                    }

                    // 5. Read SASLResponse ('p') and verify proof using same inputs
                    assertEquals('p'.code, dis.read())
                    val p2Len = dis.readInt()
                    val p2Body = ByteArray(p2Len - 4)
                    dis.readFully(p2Body)
                    val clientFinal = String(p2Body, StandardCharsets.UTF_8)
                    assertTrue(clientFinal.contains(",p="))

                    // Compute expected server signature
                    val salt = java.util.Base64.getDecoder().decode(saltB64)
                    val saltedPw = ScramSession.pbkdf2HmacSha256(
                        "secret".toByteArray(StandardCharsets.UTF_8),
                        salt,
                        4096
                    )
                    val serverKey = ScramSession.hmacSha256(saltedPw, "Server Key".toByteArray(StandardCharsets.UTF_8))
                    val authMsg = "n=,r=$clientNonce,$serverFirst,c=biws,r=${clientNonce}SrvNonce"
                    val sig = ScramSession.hmacSha256(serverKey, authMsg.toByteArray(StandardCharsets.UTF_8))
                    val sigB64 = java.util.Base64.getEncoder().encodeToString(sig)

                    // 6. Send AuthenticationSASLFinal (12), AuthenticationOk (0), ReadyForQuery ('Z')
                    writeBackendMsg(dos, 'R') {
                        writeInt(12)
                        write("v=$sigB64".toByteArray(StandardCharsets.UTF_8))
                    }
                    writeBackendMsg(dos, 'R') { writeInt(0) }
                    writeBackendMsg(dos, 'Z') { writeByte('I'.code) }

                    // 7. Read Extended Query: Parse('P'), Bind('B'), Describe('D'), Execute('E'), Sync('S')
                    for (expectedType in listOf('P', 'B', 'D', 'E', 'S')) {
                        assertEquals(expectedType.code, dis.read())
                        val len = dis.readInt()
                        dis.readFully(ByteArray(len - 4))
                    }

                    // 8. Send ParseComplete, BindComplete, RowDescription, DataRow, CommandComplete, ReadyForQuery
                    writeBackendMsg(dos, '1') {}
                    writeBackendMsg(dos, '2') {}
                    writeBackendMsg(dos, 'T') {
                        writeShort(4) // 4 columns
                        for (col in listOf("rec_uid", "entry_tag", "vip_flag", "notes")) {
                            write((col + "\u0000").toByteArray(StandardCharsets.UTF_8))
                            writeInt(0)
                            writeShort(0)
                            writeInt(25)
                            writeShort(-1)
                            writeInt(-1)
                            writeShort(0)
                        }
                    }
                    writeBackendMsg(dos, 'D') {
                        writeShort(4)
                        val v1 = "42".toByteArray(StandardCharsets.UTF_8)
                        writeInt(v1.size); write(v1)
                        val v2 = "ivan".toByteArray(StandardCharsets.UTF_8)
                        writeInt(v2.size); write(v2)
                        val v3 = "t".toByteArray(StandardCharsets.UTF_8)
                        writeInt(v3.size); write(v3)
                        writeInt(-1) // null
                    }
                    writeBackendMsg(dos, 'C') {
                        write("SELECT 1\u0000".toByteArray(StandardCharsets.UTF_8))
                    }
                    writeBackendMsg(dos, 'Z') { writeByte('I'.code) }

                    // 9. Expect Terminate ('X')
                    assertEquals('X'.code, dis.read())
                    assertEquals(4, dis.readInt())
                }
            }
        }

        val client = PgWireClient(
            host = "127.0.0.1",
            port = server.localPort,
            database = "defaultdb",
            user = "avnadmin",
            password = "secret",
            sslRequired = false
        )
        client.connect()
        client.use { c ->
            val result = c.execute(
                "SELECT rec_uid, entry_tag, vip_flag, notes FROM banka_profiles_vault WHERE rec_uid = \$1 AND vip_flag = \$2 AND notes IS NOT DISTINCT FROM \$3",
                listOf(42, true, null)
            )
            assertEquals(1, result.rows.size)
            assertEquals(1, result.affectedRows)
            val row = result.rows[0]
            assertEquals(42, row.getInt("rec_uid"))
            assertEquals("ivan", row.getString("entry_tag"))
            assertTrue(row.getBoolean("vip_flag"))
            assertFalse(row.getBoolean("missing_col", default = false))
            assertNull(row.getString("notes"))
        }

        serverThread.join(5_000)
    }

    @Test
    fun `pg wire client sends float8 and float4 OIDs for double and float parameters`() {
        var capturedOids = emptyList<Int>()
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val serverThread = thread(start = true) {
            server.use { ss ->
                ss.accept().use { sock ->
                    val dis = DataInputStream(sock.getInputStream())
                    val dos = DataOutputStream(sock.getOutputStream())

                    val startupLen = dis.readInt()
                    dis.readFully(ByteArray(startupLen - 4))
                    writeBackendMsg(dos, 'R') { writeInt(0) }
                    writeBackendMsg(dos, 'Z') { writeByte('I'.code) }

                    assertEquals('P'.code, dis.read())
                    val pLen = dis.readInt()
                    val pBody = ByteArray(pLen - 4)
                    dis.readFully(pBody)
                    val pDis = DataInputStream(ByteArrayInputStream(pBody))
                    // skip unnamed statement '\0' and sql string '\0'
                    while (pDis.read() != 0) Unit
                    while (pDis.read() != 0) Unit
                    val paramCount = pDis.readShort().toInt()
                    capturedOids = List(paramCount) { pDis.readInt() }

                    for (expectedType in listOf('B', 'D', 'E', 'S')) {
                        assertEquals(expectedType.code, dis.read())
                        val len = dis.readInt()
                        dis.readFully(ByteArray(len - 4))
                    }

                    writeBackendMsg(dos, '1') {}
                    writeBackendMsg(dos, '2') {}
                    writeBackendMsg(dos, 'n') {}
                    writeBackendMsg(dos, 'C') { write("INSERT 0 1\u0000".toByteArray(StandardCharsets.UTF_8)) }
                    writeBackendMsg(dos, 'Z') { writeByte('I'.code) }

                    assertEquals('X'.code, dis.read())
                    assertEquals(4, dis.readInt())
                }
            }
        }

        val client = PgWireClient(
            host = "127.0.0.1",
            port = server.localPort,
            database = "defaultdb",
            user = "avnadmin",
            password = "secret",
            sslRequired = false
        )
        client.connect()
        client.use { c ->
            c.execute(
                "INSERT INTO banka_crypto_orders (expected_rub, amount_gram_nano, discount_pct, memo_tag) VALUES (\$1, \$2, \$3, \$4)",
                listOf(199.5, 50_000_000_000L, 10, "GDZ1-12345")
            )
        }
        serverThread.join(5_000)
        assertEquals(listOf(701, 20, 23, 25), capturedOids)
    }

    private fun writeBackendMsg(dos: DataOutputStream, type: Char, block: DataOutputStream.() -> Unit) {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).block()
        val body = baos.toByteArray()
        dos.writeByte(type.code)
        dos.writeInt(4 + body.size)
        dos.write(body)
        dos.flush()
    }
}
