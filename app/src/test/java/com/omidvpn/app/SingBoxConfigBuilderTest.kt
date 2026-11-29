package com.omidvpn.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SingBoxConfigBuilderTest {
    private fun config(link: String) = SingBoxConfigBuilder.fromShareLink(link)
    private fun outbound(link: String): JSONObject =
        config(link).getJSONArray("outbounds").getJSONObject(0)

    @Test fun buildsVlessRealityOutbound() {
        val ob = outbound("vless://123e4567-e89b-12d3-a456-426614174000@example.com:443?security=reality&pbk=key&sid=abcd&sni=example.com#test")
        assertEquals("vless", ob.getString("type"))
        assertEquals("example.com", ob.getString("server"))
        assertTrue(ob.getJSONObject("tls").getJSONObject("reality").getBoolean("enabled"))
    }

    @Test fun buildsVlessWsWithHostHeader() {
        val ob = outbound("vless://123e4567-e89b-12d3-a456-426614174000@ws.example:80?type=ws&path=%2Fchat&host=cdn.example")
        val transport = ob.getJSONObject("transport")
        assertEquals("ws", transport.getString("type"))
        assertEquals("/chat", transport.getString("path"))
        assertEquals("cdn.example", transport.getJSONObject("headers").getString("Host"))
    }

    @Test fun buildsVmessWsOutbound() {
        val payload = Base64.getEncoder().encodeToString("""{"add":"vm.example","port":443,"id":"123e4567-e89b-12d3-a456-426614174000","net":"ws","path":"/path","host":"cdn.example","tls":"tls"}""".toByteArray())
        val ob = outbound("vmess://$payload")
        assertEquals("vmess", ob.getString("type"))
        assertEquals("ws", ob.getJSONObject("transport").getString("type"))
        assertTrue(ob.getJSONObject("tls").getBoolean("enabled"))
    }

    @Test fun buildsTrojanTlsOutbound() {
        val ob = outbound("trojan://secret@tr.example:443?security=tls&sni=tr.example")
        assertEquals("trojan", ob.getString("type"))
        assertEquals("secret", ob.getString("password"))
        assertTrue(ob.getJSONObject("tls").getBoolean("enabled"))
    }

    @Test fun buildsLegacyBase64ShadowsocksOutbound() {
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("aes-128-gcm:pass@ss.example:8388".toByteArray())
        val ob = outbound("ss://$payload")
        assertEquals("shadowsocks", ob.getString("type"))
        assertEquals("aes-128-gcm", ob.getString("method"))
        assertEquals(8388, ob.getInt("server_port"))
    }

    @Test fun configHasTunAndProxyFinalRoute() {
        val cfg = config("vless://123e4567-e89b-12d3-a456-426614174000@vpn.example:443")
        assertEquals("tun", cfg.getJSONArray("inbounds").getJSONObject(0).getString("type"))
        assertEquals("proxy", cfg.getJSONObject("route").getString("final"))
        assertEquals("direct", cfg.getJSONArray("outbounds").getJSONObject(1).getString("tag"))
    }

    @Test fun rejectsMissingVlessUuid() {
        assertFails("vless://example.com:443", "UUID")
    }

    @Test fun rejectsTrojanWithoutPassword() {
        assertFails("trojan://@example.com:443", "رمز")
    }

    @Test fun rejectsUnsupportedTransport() {
        assertFails("vless://123e4567-e89b-12d3-a456-426614174000@example.com:443?type=kcp", "Transport")
    }

    @Test fun rejectsUnsupportedProtocol() {
        assertFails("wireguard://example", "پشتیبانی")
    }

    private fun assertFails(link: String, expectedMessage: String) {
        try {
            config(link)
            throw AssertionError("Expected invalid link to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains(expectedMessage))
        }
    }
}
