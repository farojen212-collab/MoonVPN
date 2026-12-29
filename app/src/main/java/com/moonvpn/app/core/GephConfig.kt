package com.moonvpn.app.core

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * The geph5-client engine configuration.
 *
 * The engine's `Config` is `#[serde(deny_unknown_fields)]` (geph5-misc-rpc `client_config.rs`,
 * MPL-2.0), so a stray key is a fatal startup error: every key written here is one of that
 * struct's and [KEYS] pins the set.
 *
 * The broker routes and the verification keys are the ones the official Geph apps embed, as
 * collected by MLM VPN (GPL-3.0, https://github.com/mlmvpn).
 */
object GephConfig {

    val KEYS = listOf(
        "socks5_listen", "http_proxy_listen", "pac_listen", "control_listen", "control_listen_unix",
        "exit_constraint", "allow_direct", "cache", "broker", "tunneled_broker", "broker_keys",
        "port_forward", "spoof_dns", "passthrough_china", "allow_lan", "dry_run", "credentials",
        "sess_metadata", "task_limit"
    )

    fun build(
        socksPort: Int?,
        controlSocket: String,
        cacheFile: String,
        secret: String,
        dryRun: Boolean
    ): JSONObject = JSONObject().apply {
        put("socks5_listen", socksPort?.let { "127.0.0.1:$it" } ?: JSONObject.NULL)
        put("http_proxy_listen", JSONObject.NULL)
        put("pac_listen", JSONObject.NULL)
        // A TCP control port is unauthenticated; a unix socket in our own directory is not
        // reachable by other apps.
        put("control_listen", JSONObject.NULL)
        put("control_listen_unix", controlSocket)
        put("exit_constraint", "auto")
        put("allow_direct", false)
        put("cache", cacheFile)
        put("broker", broker())
        put("tunneled_broker", JSONObject().put("direct", "https://broker.geph.io"))
        put("broker_keys", brokerKeys())
        put("port_forward", JSONArray())
        put("spoof_dns", false)
        put("passthrough_china", false)
        put("allow_lan", true)
        put("dry_run", dryRun)
        put("credentials", JSONObject().put("secret", secret))
        put("sess_metadata", JSONObject().put("filter", JSONObject().put("nsfw", false).put("ads", false)))
        put("task_limit", JSONObject.NULL)
    }

    /** Four broker paths raced at once, each keyed by the milliseconds after start it joins. */
    fun broker(): JSONObject = JSONObject().put(
        "priority_race",
        JSONObject()
            .put(
                "2500",
                JSONObject().put(
                    "aws_lambda",
                    JSONObject()
                        .put("function_name", "geph-lambda-bouncer")
                        .put("region", "us-east-1")
                        .put(
                            "obfs_key",
                            "855MJGAMB58MCPJBB97NADJ36D64WM2T:C4TN2M1H68VNMRVCCH57GDV2C5VN6V3RB8QMWP235D0P4RT2ACV7GVTRCHX3EC37"
                        )
                )
            )
            .put(
                "1500",
                JSONObject().put(
                    "fronted",
                    JSONObject()
                        .put("front", "https://kubernetes.io/")
                        .put("host", "svitania-naidallszei-2.netlify.app")
                        .put("override_dns", JSONArray().put("75.2.60.5:443"))
                )
            )
            .put(
                "500",
                JSONObject().put(
                    "fronted",
                    JSONObject()
                        .put("front", "https://kubernetes.io/")
                        .put("host", "svitania-naidallszei-2.netlify.app")
                )
            )
            .put(
                "0",
                JSONObject().put(
                    "fronted",
                    JSONObject()
                        .put("front", "https://www.cdn77.com/")
                        .put("host", "1826209743.rsc.cdn77.org")
                )
            )
    )

    /** The keys that verify what the broker signs. */
    fun brokerKeys(): JSONObject = JSONObject()
        .put("master", "88c1d2d4197bed815b01a22cadfc6c35aa246dddb553682037a118aebfaa3954")
        .put("mizaru_free", "0558216cbab7a9c46f298f4c26e171add9af87d0694988b8a8fe52ee932aa754")
        .put("mizaru_plus", "cf6f58868c6d9459b3a63bc2bd86165631b3e916bad7f62b578cd9614e0bcb3b")
        .put(
            "mizaru_bw",
            "3082010a0282010100d0ae53a794ea37bf2e100cb3a872177ec6c11e8375fdcbf92960ce0293465674eb1426a1841b7622a58979a5ff3f8aa2301a621545e9b90bb39d1a6bfda19d6ca1aae74a3192ddfd2b9558eb652c3c2c22f42bdde272852fb67d93cae5846213512c474bf799844aee019bf718f6fa64223be06364459fc8dec66796b141d450d730c4fffe1cac7df8f05591560afa44bcf274f6c0e2303b39c21ab09d19b459ee594512b8341f3d407c026e2509f42c6d89f82f6a3a36fd5c05ad423cd99ad39089403eb9122ea60ef6648afff65438e8e26ce41fa55b9b18741965c77a627bae947bd38fc345e9adab42d6c458f6e194e4232cfd3f04924d5a5e932fe769610203010001"
        )

    /** Names this account's cache file: the engine keeps its auth token inside it. */
    fun cacheTag(secret: String): String =
        sha256Hex(JSONObject().put("secret", secret).toString()).take(32)

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
