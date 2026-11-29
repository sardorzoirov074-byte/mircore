package com.v2ray.ang.core

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.ConfigResult
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil

/**
 * MIRCORE "Rus saytlari VPN'siz": .ru/.su/.рф domenlari va Rossiya IP'lari VPN'siz, to'g'ridan-to'g'ri
 * ochiladi (bank, Gosuslugi, Ozon va h.k.). Oddiy va maxsus (JSON) konfiglarga birdek qo'llanadi.
 * geosite fayliga bog'liq emas: domen zonalari va geoip:ru ishlatiladi.
 */
object McRouting {
    const val PREF_RU_DIRECT = "pref_mc_ru_direct"
    private const val MARK = "mircore-ru-direct"
    private val RU_DOMAINS = listOf(
        "domain:ru", "domain:su", "domain:xn--p1ai",
        "domain:vk.com", "domain:vk.me", "domain:userapi.com", "domain:vkuser.net",
        "domain:yandex.net", "domain:yandex.com", "domain:yastatic.net",
        "domain:ok.ru", "domain:mycdn.me"
    )

    fun enabled(): Boolean = MmkvManager.decodeSettingsBool(PREF_RU_DIRECT, true)

    fun apply(result: ConfigResult): ConfigResult {
        if (!result.status || result.content.isBlank() || !enabled()) return result
        return try {
            val json = JsonUtil.parseString(result.content)?.takeIf { it.isJsonObject }?.asJsonObject ?: return result
            val outbounds = json.get("outbounds")?.takeIf { it.isJsonArray }?.asJsonArray ?: return result
            val directTag = outbounds.firstNotNullOfOrNull { el ->
                val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@firstNotNullOfOrNull null
                val proto = o.get("protocol")?.takeIf { it.isJsonPrimitive }?.asString
                if (proto == "freedom") o.get("tag")?.takeIf { it.isJsonPrimitive }?.asString else null
            } ?: AppConfig.TAG_DIRECT.also { tag ->
                outbounds.add(JsonObject().apply {
                    addProperty("protocol", "freedom")
                    addProperty("tag", tag)
                })
            }
            val routing = json.get("routing")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: JsonObject().also { json.add("routing", it) }
            val rules = routing.get("rules")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: JsonArray().also { routing.add("rules", it) }
            if (rules.any { it.isJsonObject && it.asJsonObject.get("ruleTag")?.takeIf { t -> t.isJsonPrimitive }?.asString == MARK }) {
                return result
            }
            // Hamma narsani ushlaydigan oxirgi qoidadan (network tcp,udp) oldin qo'yiladi
            var at = rules.size()
            for (i in 0 until rules.size()) {
                val r = rules[i].takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val keys = r.keySet() - setOf("type", "outboundTag", "balancerTag", "ruleTag", "remarks", "network")
                if (keys.isEmpty() && r.has("network")) {
                    at = i
                    break
                }
            }
            val domainRule = JsonObject().apply {
                addProperty("type", "field")
                addProperty("ruleTag", MARK)
                add("domain", JsonArray().apply { RU_DOMAINS.forEach { add(it) } })
                addProperty("outboundTag", directTag)
            }
            val ipRule = JsonObject().apply {
                addProperty("type", "field")
                addProperty("ruleTag", "$MARK-ip")
                add("ip", JsonArray().apply { add("geoip:ru") })
                addProperty("outboundTag", directTag)
            }
            val newRules = JsonArray()
            for (i in 0 until rules.size()) {
                if (i == at) {
                    newRules.add(domainRule)
                    newRules.add(ipRule)
                }
                newRules.add(rules[i])
            }
            if (at >= rules.size()) {
                newRules.add(domainRule)
                newRules.add(ipRule)
            }
            routing.add("rules", newRules)
            result.copy(content = JsonUtil.toJsonPretty(json) ?: result.content)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "MIRCORE: ru-direct rules not applied", e)
            result
        }
    }
}
