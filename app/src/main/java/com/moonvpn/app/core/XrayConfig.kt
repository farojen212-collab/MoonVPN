package com.moonvpn.app.core

import org.json.JSONArray
import org.json.JSONObject

object XrayConfig {

    data class Options(
        val bypassIran: Boolean = false,
        val localDns: Boolean = false,
        val dnsServers: List<String> = listOf("1.1.1.1", "8.8.8.8"),
        val mtu: Int = 1500
    )

    fun buildOutbound(link: String): JSONObject? {
        val l = link.trim()
        return try {
            when (l.substringBefore("://", "").lowercase()) {
                "vless" -> vlessOutbound(l)
                "vmess" -> vmessOutbound(l)
                "trojan" -> trojanOutbound(l)
                "ss" -> ssOutbound(l)
                "wireguard" -> wireguardOutbound(l)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class DnsPlan(
        val forceTunDns: Boolean = false,
        val tag: String? = null,
        val servers: List<String>? = null
    )

    const val SOCKS_DNS_TAG = "dns-internal"

    fun buildFullConfig(link: String, hosts: Map<String, List<String>>, opts: Options): String? {
        val outbound = buildOutbound(link) ?: return null
        applySockopt(outbound, hosts)
        return buildRoot(outbound, hosts, opts, DnsPlan())
    }

    fun buildWarpConfig(
        privateKey: String,
        ipv4: String,
        ipv6: String,
        reserved: List<Int>,
        endpoint: String,
        opts: Options
    ): String {
        val addresses = JSONArray().put("$ipv4/32")
        if (ipv6.isNotBlank()) addresses.put("$ipv6/128")
        val peer = JSONObject()
            .put("publicKey", WarpManager.PUBLIC_KEY)
            .put("endpoint", endpoint)
            .put("allowedIPs", JSONArray(listOf("0.0.0.0/0", "::/0")))
        val settings = JSONObject()
            .put("secretKey", privateKey)
            .put("address", addresses)
            .put("peers", JSONArray().put(peer))
            .put("mtu", 1280)
            .put("reserved", JSONArray(reserved))
            .put("noKernelTun", true)
        val proxy = JSONObject().put("tag", "proxy").put("protocol", "wireguard").put("settings", settings)
        return buildRoot(proxy, emptyMap(), opts, DnsPlan())
    }

    fun buildSocksConfig(socksPort: Int, opts: Options): String {
        val server = JSONObject().put("address", "127.0.0.1").put("port", socksPort)
        val proxy = JSONObject()
            .put("tag", "proxy")
            .put("protocol", "socks")
            .put("settings", JSONObject().put("servers", JSONArray().put(server)))
        val plan = DnsPlan(
            forceTunDns = true,
            tag = SOCKS_DNS_TAG,
            servers = listOf("https://1.1.1.1/dns-query", "https://8.8.8.8/dns-query")
        )
        return buildRoot(proxy, emptyMap(), opts, plan)
    }

    private fun buildRoot(
        proxy: JSONObject,
        hosts: Map<String, List<String>>,
        opts: Options,
        plan: DnsPlan
    ): String {
        val outbound = proxy
        val tunDns = opts.localDns || plan.forceTunDns

        val root = JSONObject()
        root.put("log", JSONObject().put("loglevel", "warning"))
        root.put("stats", JSONObject())
        root.put(
            "policy",
            JSONObject()
                .put(
                    "levels",
                    JSONObject().put(
                        "8",
                        JSONObject().put("handshake", 4).put("connIdle", 300).put("uplinkOnly", 1).put("downlinkOnly", 1)
                    )
                )
                .put("system", JSONObject().put("statsOutboundUplink", true).put("statsOutboundDownlink", true))
        )

        val tun = JSONObject()
            .put("tag", "tun")
            .put("protocol", "tun")
            .put("settings", JSONObject().put("name", "xray0").put("MTU", opts.mtu).put("userLevel", 8))
            .put(
                "sniffing",
                JSONObject().put("enabled", true).put("destOverride", JSONArray(listOf("http", "tls", "quic")))
            )
        root.put("inbounds", JSONArray().put(tun))

        val outbounds = JSONArray()
        outbounds.put(outbound)
        outbounds.put(
            JSONObject().put("tag", "direct").put("protocol", "freedom")
                .put("streamSettings", JSONObject().put("sockopt", JSONObject().put("domainStrategy", "UseIP")))
        )
        outbounds.put(
            JSONObject().put("tag", "block").put("protocol", "blackhole")
                .put("settings", JSONObject().put("response", JSONObject().put("type", "http")))
        )
        outbounds.put(JSONObject().put("tag", "dns-out").put("protocol", "dns"))
        root.put("outbounds", outbounds)

        val rules = JSONArray()
        if (tunDns) {
            rules.put(
                JSONObject().put("type", "field").put("inboundTag", JSONArray(listOf("tun")))
                    .put("port", "53").put("outboundTag", "dns-out")
            )
        }
        if (plan.tag != null) {
            rules.put(
                JSONObject().put("type", "field").put("inboundTag", JSONArray(listOf(plan.tag)))
                    .put("outboundTag", "proxy")
            )
        }
        rules.put(
            JSONObject().put("type", "field").put("ip", JSONArray(listOf("geoip:private")))
                .put("outboundTag", "direct")
        )
        if (opts.bypassIran) {
            rules.put(
                JSONObject().put("type", "field").put("domain", JSONArray(listOf("domain:ir", "geosite:category-ir")))
                    .put("outboundTag", "direct")
            )
            rules.put(
                JSONObject().put("type", "field").put("ip", JSONArray(listOf("geoip:ir")))
                    .put("outboundTag", "direct")
            )
        }
        root.put("routing", JSONObject().put("domainStrategy", "AsIs").put("rules", rules))

        val hostsJson = JSONObject()
        for ((domain, ips) in hosts) {
            if (ips.isEmpty()) continue
            hostsJson.put(domain, if (ips.size == 1) ips[0] else JSONArray(ips))
        }
        val servers = JSONArray()
        val serverList = plan.servers ?: if (opts.localDns) opts.dnsServers else emptyList()
        serverList.filter { it.isNotBlank() }.forEach { servers.put(it) }
        val dns = JSONObject().put("hosts", hostsJson).put("servers", servers)
        if (plan.tag != null) dns.put("tag", plan.tag)
        root.put("dns", dns)
        return root.toString()
    }

    private fun applySockopt(outbound: JSONObject, hosts: Map<String, List<String>>) {
        val address = serverAddress(outbound) ?: return
        if (ShareLinkParser.isIp(address)) return
        if (!hosts.containsKey(address)) return
        val stream = outbound.optJSONObject("streamSettings") ?: JSONObject().also { outbound.put("streamSettings", it) }
        val sockopt = JSONObject()
            .put("domainStrategy", "UseIP")
            .put(
                "happyEyeballs",
                JSONObject().put("tryDelayMs", 250).put("interleave", 2)
            )
        stream.put("sockopt", sockopt)
    }

    private fun serverAddress(outbound: JSONObject): String? {
        val settings = outbound.optJSONObject("settings") ?: return null
        val vnext = settings.optJSONArray("vnext")
        if (vnext != null && vnext.length() > 0) {
            return vnext.optJSONObject(0)?.optString("address")?.ifBlank { null }
        }
        val servers = settings.optJSONArray("servers")
        if (servers != null && servers.length() > 0) {
            return servers.optJSONObject(0)?.optString("address")?.ifBlank { null }
        }
        return null
    }

    private fun vlessOutbound(link: String): JSONObject? {
        val u = ShareLinkParser.parseUri(link) ?: return null
        val id = u.userInfo.trim()
        if (id.isEmpty()) return null
        val q = u.query
        val sec = ShareLinkParser.normalizeSecurity(q["security"])
        if (sec == "reality" && q["pbk"].isNullOrBlank()) return null
        val flow = q["flow"].orEmpty().trim().let { if (it == "xtls-rprx-vision") it else "" }
        val encryption = q["encryption"].orEmpty().trim().ifBlank { "none" }
        val user = JSONObject().put("id", id).put("encryption", encryption)
        if (flow.isNotEmpty()) user.put("flow", flow)
        val settings = JSONObject().put(
            "vnext",
            JSONArray().put(
                JSONObject().put("address", u.host).put("port", u.port).put("users", JSONArray().put(user))
            )
        )
        return baseOutbound("vless", settings, u, sec)
    }

    private fun vmessOutbound(link: String): JSONObject? {
        val o = ShareLinkParser.decodeVmess(link) ?: return null
        val host = o.optString("add").trim().trim('[', ']')
        val port = o.optString("port").trim().toIntOrNull() ?: return null
        val id = o.optString("id").trim()
        if (host.isBlank() || id.isBlank() || port !in 1..65535) return null
        val net = ShareLinkParser.normalizeNetwork(o.optString("net")) ?: return null
        val aid = o.optString("aid").trim().toIntOrNull() ?: 0
        val scy = o.optString("scy").trim().ifBlank { "auto" }
        val user = JSONObject().put("id", id).put("alterId", aid).put("security", scy)
        val settings = JSONObject().put(
            "vnext",
            JSONArray().put(
                JSONObject().put("address", host).put("port", port).put("users", JSONArray().put(user))
            )
        )
        val tlsFlag = o.optString("tls").trim().lowercase()
        val sec = if (tlsFlag == "tls") "tls" else "none"
        val q = HashMap<String, String>()
        q["type"] = net
        q["host"] = o.optString("host").trim()
        q["path"] = o.optString("path").trim()
        q["headertype"] = o.optString("type").trim()
        q["sni"] = o.optString("sni").trim()
        q["alpn"] = o.optString("alpn").trim()
        q["fp"] = o.optString("fp").trim()
        q["security"] = sec
        val u = ShareLinkParser.ParsedUri("", host, port, q, o.optString("ps"))
        return baseOutbound("vmess", settings, u, sec)
    }

    private fun trojanOutbound(link: String): JSONObject? {
        val u = ShareLinkParser.parseUri(link) ?: return null
        if (u.userInfo.isBlank()) return null
        val secRaw = u.query["security"]?.trim()?.lowercase()
        val sec = if (secRaw.isNullOrEmpty()) "tls" else ShareLinkParser.normalizeSecurity(secRaw)
        if (sec == "reality" && u.query["pbk"].isNullOrBlank()) return null
        val settings = JSONObject().put(
            "servers",
            JSONArray().put(JSONObject().put("address", u.host).put("port", u.port).put("password", u.userInfo))
        )
        return baseOutbound("trojan", settings, u, sec)
    }

    private fun ssOutbound(link: String): JSONObject? {
        val p = ShareLinkParser.parseSsParts(link) ?: return null
        val settings = JSONObject().put(
            "servers",
            JSONArray().put(
                JSONObject().put("address", p.host).put("port", p.port).put("method", p.method).put("password", p.password)
            )
        )
        return JSONObject().put("tag", "proxy").put("protocol", "shadowsocks").put("settings", settings)
    }

    private fun wireguardOutbound(link: String): JSONObject? {
        val p = ShareLinkParser.parseWireGuard(link) ?: return null
        val endpoint = if (':' in p.host) "[${p.host}]:${p.port}" else "${p.host}:${p.port}"
        val peer = JSONObject()
            .put("publicKey", p.publicKey)
            .put("endpoint", endpoint)
            .put("allowedIPs", JSONArray(listOf("0.0.0.0/0", "::/0")))
        if (p.preSharedKey.isNotBlank()) peer.put("preSharedKey", p.preSharedKey)
        val settings = JSONObject()
            .put("secretKey", p.privateKey)
            .put("address", JSONArray(p.addresses))
            .put("peers", JSONArray().put(peer))
            .put("mtu", p.mtu)
            .put("noKernelTun", true)
        if (p.reserved.isNotEmpty()) settings.put("reserved", JSONArray(p.reserved))
        return JSONObject().put("tag", "proxy").put("protocol", "wireguard").put("settings", settings)
    }

    private fun baseOutbound(
        protocol: String,
        settings: JSONObject,
        u: ShareLinkParser.ParsedUri,
        sec: String
    ): JSONObject? {
        val q = u.query
        val net = ShareLinkParser.normalizeNetwork(q["type"]) ?: return null
        val host = q["host"].orEmpty().trim()
        val path = q["path"].orEmpty().trim()
        val sniParam = (q["sni"] ?: q["peer"]).orEmpty().trim()
        val fp = q["fp"].orEmpty().trim()
        val alpn = q["alpn"].orEmpty().trim()
        val insecure = q["allowinsecure"] == "1" || q["insecure"] == "1" ||
            q["allowinsecure"].equals("true", true) || q["insecure"].equals("true", true)
        val pbk = q["pbk"].orEmpty().trim()
        val sid = q["sid"].orEmpty().trim()
        val spx = q["spx"].orEmpty().trim()
        val headerType = q["headertype"].orEmpty().trim()
        val serviceName = q["servicename"].orEmpty().trim().ifBlank { q["path"].orEmpty().trim() }
        val mode = q["mode"].orEmpty().trim()
        val authority = q["authority"].orEmpty().trim()

        val outbound = JSONObject().put("tag", "proxy").put("protocol", protocol).put("settings", settings)
        val sni = sniParam.ifBlank {
            host.takeIf { it.isNotBlank() && !ShareLinkParser.isIp(it) }
                ?: u.host.takeIf { !ShareLinkParser.isIp(it) }
                ?: ""
        }

        val stream = JSONObject().put("network", net)
        if (sec == "tls" || sec == "reality") {
            stream.put("security", sec)
            val tls = JSONObject()
            if (sec == "reality") {
                tls.put("serverName", sni)
                tls.put("fingerprint", fp.ifBlank { "chrome" })
                tls.put("publicKey", pbk)
                tls.put("shortId", sid)
                tls.put("spiderX", spx.ifBlank { "/" })
            } else {
                tls.put("allowInsecure", insecure)
                if (sni.isNotBlank()) tls.put("serverName", sni)
                if (fp.isNotBlank()) tls.put("fingerprint", fp)
                if (alpn.isNotBlank()) {
                    tls.put("alpn", JSONArray(alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }))
                }
            }
            stream.put(if (sec == "reality") "realitySettings" else "tlsSettings", tls)
        }

        when (net) {
            "tcp" -> if (headerType.equals("http", true)) {
                val hosts = host.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val request = JSONObject()
                    .put("path", JSONArray(listOf(path.ifBlank { "/" })))
                    .put("headers", JSONObject().put("Host", JSONArray(hosts)))
                stream.put(
                    "tcpSettings",
                    JSONObject().put("header", JSONObject().put("type", "http").put("request", request))
                )
            }
            "ws" -> {
                val ws = JSONObject().put("path", path.ifBlank { "/" })
                if (host.isNotBlank()) ws.put("host", host)
                stream.put("wsSettings", ws)
            }
            "grpc" -> {
                val grpc = JSONObject().put("serviceName", serviceName).put("multiMode", mode.equals("multi", true))
                if (authority.isNotBlank()) grpc.put("authority", authority)
                stream.put("grpcSettings", grpc)
            }
            "xhttp" -> {
                val xhttp = JSONObject().put("path", path.ifBlank { "/" })
                if (host.isNotBlank()) xhttp.put("host", host)
                if (mode.isNotBlank()) xhttp.put("mode", mode)
                stream.put("xhttpSettings", xhttp)
            }
            "httpupgrade" -> {
                val hu = JSONObject().put("path", path.ifBlank { "/" })
                if (host.isNotBlank()) hu.put("host", host)
                stream.put("httpupgradeSettings", hu)
            }
            "h2" -> {
                val hosts = host.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                stream.put("httpSettings", JSONObject().put("host", JSONArray(hosts)).put("path", path.ifBlank { "/" }))
            }
            "kcp" -> {
                val maskSettings = JSONObject()
                if (headerType.isNotBlank() && !headerType.equals("none", true)) {
                    maskSettings.put("header", if (headerType.equals("wechat-video", true)) "wechat" else headerType)
                }
                val seed = q["seed"].orEmpty().trim().ifBlank { path }
                if (seed.isNotBlank()) maskSettings.put("value", seed)
                val mask = JSONObject().put("type", "mkcp-legacy").put("settings", maskSettings)
                stream.put("finalmask", JSONObject().put("udp", JSONArray().put(mask)))
            }
        }
        outbound.put("streamSettings", stream)
        return outbound
    }
}
