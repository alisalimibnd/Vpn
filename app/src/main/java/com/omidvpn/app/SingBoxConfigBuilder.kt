package com.omidvpn.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Base64

/** Converts supported share links to sing-box JSON. Does not launch the VPN engine. */
internal object SingBoxConfigBuilder {
    fun fromShareLink(link: String): JSONObject {
        val clean = link.trim()
        val scheme = clean.substringBefore("://", "").lowercase()
        val outbound = when (scheme) {
            "vless" -> vless(clean)
            "vmess" -> vmess(clean)
            "trojan" -> trojan(clean)
            "ss", "shadowsocks" -> shadowsocks(clean)
            else -> throw IllegalArgumentException("پروتکل share-link پشتیبانی نمی‌شود")
        }
        return JSONObject()
            .put("log", JSONObject().put("level", "warn"))
            .put("dns", JSONObject().put("servers", JSONArray().put(JSONObject().put("tag", "dns-remote").put("address", "1.1.1.1"))))
            .put("inbounds", JSONArray().put(JSONObject()
                .put("type", "tun").put("tag", "tun-in").put("interface_name", "omidvpn")
                .put("address", JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"))
                .put("mtu", 1400).put("auto_route", true).put("strict_route", true)))
            .put("outbounds", JSONArray().put(outbound).put(JSONObject().put("type", "direct").put("tag", "direct")))
            .put("route", JSONObject().put("auto_detect_interface", true).put("final", "proxy"))
    }

    private fun vless(link: String): JSONObject {
        val uri = URI(link)
        val id = uri.userInfo ?: throw IllegalArgumentException("UUID در لینک VLESS موجود نیست")
        val q = query(uri.rawQuery)
        val ob = JSONObject().put("type", "vless").put("tag", "proxy")
            .put("server", uri.host ?: throw IllegalArgumentException("آدرس سرور نامعتبر"))
            .put("server_port", uri.port.takeIf { it in 1..65535 } ?: 443)
            .put("uuid", java.net.URLDecoder.decode(id, "UTF-8"))
            .put("packet_encoding", "xudp")
        q["flow"]?.takeIf { it.isNotBlank() }?.let { ob.put("flow", it) }
        q["encryption"]?.let { ob.put("encryption", it) }
        val security = q["security"] ?: ""
        if (security == "tls" || security == "reality") {
            val tls = JSONObject().put("enabled", true).put("server_name", q["sni"] ?: q["serverName"] ?: uri.host)
            if (q["allowInsecure"] == "1" || q["allowInsecure"] == "true") tls.put("insecure", true)
            q["alpn"]?.let { tls.put("alpn", JSONArray(it.split(",").map(String::trim))) }
            if (security == "reality") {
                val reality = JSONObject().put("enabled", true)
                q["pbk"]?.let { reality.put("public_key", it) }
                q["sid"]?.let { reality.put("short_id", it) }
                tls.put("reality", reality)
            }
            q["fp"]?.let { tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", it)) }
            ob.put("tls", tls)
        }
        transport(ob, q)
        return ob
    }


    private fun trojan(link: String): JSONObject {
        val uri = URI(link)
        val password = uri.userInfo?.let { java.net.URLDecoder.decode(it, "UTF-8") }
            ?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("رمز Trojan موجود نیست")
        val host = uri.host ?: throw IllegalArgumentException("آدرس سرور نامعتبر")
        val q = query(uri.rawQuery)
        val ob = JSONObject().put("type", "trojan").put("tag", "proxy")
            .put("server", host).put("server_port", uri.port.takeIf { it in 1..65535 } ?: 443)
            .put("password", password)
        val tls = JSONObject().put("enabled", q["security"]?.equals("none", true) != true)
        if (tls.optBoolean("enabled")) {
            tls.put("server_name", q["sni"] ?: q["peer"] ?: host)
            if (q["allowInsecure"] == "1" || q["allowInsecure"] == "true") tls.put("insecure", true)
            q["alpn"]?.let { tls.put("alpn", JSONArray(it.split(",").map(String::trim))) }
            q["fp"]?.let { tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", it)) }
        }
        ob.put("tls", tls)
        transport(ob, q)
        return ob
    }

    private fun shadowsocks(link: String): JSONObject {
        val raw = link.substringAfter("://").substringBefore("#")
        val uri = runCatching { URI(link) }.getOrNull()
        var host = uri?.host
        var port = uri?.port ?: -1
        var userInfo = uri?.userInfo
        if (userInfo.isNullOrBlank()) {
            val decoded = runCatching { String(Base64.getDecoder().decode(raw), Charsets.UTF_8) }.recoverCatching { String(Base64.getUrlDecoder().decode(raw), Charsets.UTF_8) }.getOrNull()
            if (decoded != null && decoded.contains("@")) {
                val credential = decoded.substringBefore("@")
                val endpoint = decoded.substringAfter("@")
                userInfo = credential
                val endpointUri = runCatching { URI("ss://$endpoint") }.getOrNull()
                host = endpointUri?.host
                port = endpointUri?.port ?: -1
            }
        }
        val credentials = userInfo?.let { info ->
            val decoded = runCatching { String(Base64.getDecoder().decode(info), Charsets.UTF_8) }.recoverCatching { String(Base64.getUrlDecoder().decode(info), Charsets.UTF_8) }.getOrNull()
            decoded?.takeIf { it.contains(":") } ?: info
        } ?: throw IllegalArgumentException("اطلاعات Shadowsocks موجود نیست")
        val method = credentials.substringBefore(":")
        val password = credentials.substringAfter(":", "")
        if (method.isBlank() || password.isBlank()) throw IllegalArgumentException("روش رمزنگاری یا رمز Shadowsocks نامعتبر است")
        if (host.isNullOrBlank() || port !in 1..65535) throw IllegalArgumentException("آدرس/پورت Shadowsocks نامعتبر است")
        return JSONObject().put("type", "shadowsocks").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("method", method).put("password", password)
    }

    private fun vmess(link: String): JSONObject {
        val payload = link.substringAfter("://").substringBefore('#')
        val decoded = runCatching { String(Base64.getMimeDecoder().decode(payload), Charsets.UTF_8) }.getOrElse { payload }
        val data = JSONObject(decoded)
        val host = data.optString("add").takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("VMess host نامعتبر")
        val ob = JSONObject().put("type", "vmess").put("tag", "proxy").put("server", host).put("server_port", data.optInt("port", 443))
            .put("uuid", data.optString("id")).put("security", data.optString("scy", "auto"))
        if (data.optString("tls").equals("tls", true) || data.optString("tls").equals("true", true)) {
            val tls = JSONObject().put("enabled", true).put("server_name", data.optString("sni").takeIf { it.isNotBlank() } ?: host)
            data.optString("fp").takeIf { it.isNotBlank() }?.let { tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", it)) }
            ob.put("tls", tls)
        }
        val q = mutableMapOf<String,String>()
        q["type"] = data.optString("net", "tcp")
        q["path"] = data.optString("path")
        q["host"] = data.optString("host")
        q["serviceName"] = data.optString("path").substringBefore("?")
        data.optString("host").takeIf { it.isNotBlank() }?.let { q["host"] = it }
        transport(ob, q)
        return ob
    }

    private fun transport(ob: JSONObject, q: Map<String,String>) {
        when ((q["type"] ?: "tcp").lowercase()) {
            "ws" -> ob.put("transport", JSONObject().put("type", "ws").put("path", q["path"] ?: "/")
                .put("headers", JSONObject().put("Host", q["host"] ?: "")))
            "grpc" -> ob.put("transport", JSONObject().put("type", "grpc").put("service_name", q["serviceName"] ?: q["path"] ?: ""))
            "http", "h2" -> ob.put("transport", JSONObject().put("type", "http").put("host", JSONArray().put(q["host"] ?: "")).put("path", q["path"] ?: "/"))
            "tcp" -> Unit
            else -> throw IllegalArgumentException("Transport نامعتبر/پشتیبانی‌نشده")
        }
    }

    private fun query(raw: String?): Map<String,String> = raw.orEmpty().split("&").mapNotNull { part ->
        val key = part.substringBefore("=").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        key to java.net.URLDecoder.decode(part.substringAfter("=", ""), "UTF-8")
    }.toMap()
}
