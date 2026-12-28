package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalGuestStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSave(): PlayerSave? {
        val raw = prefs.getString(KEY_SAVE, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val upgradesObj = obj.optJSONObject("upgrades")
            val upgradesMap = mutableMapOf<String, Long>()
            if (upgradesObj != null) {
                val keys = upgradesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    upgradesMap[k] = upgradesObj.optLong(k, 0L).coerceAtLeast(0L)
                }
            }
            PlayerSave(
                userId = "guest_local",
                displayName = obj.optString("displayName", "Ospite"),
                cash = obj.optDouble("cash", 10.0).coerceAtLeast(0.0),
                lifetimeEarnings = obj.optDouble("lifetimeEarnings", 10.0).coerceAtLeast(0.0),
                totalEarningsAllTime = obj.optDouble("totalEarningsAllTime", 10.0).coerceAtLeast(0.0),
                storedCarrots = obj.optDouble("storedCarrots", 0.0).coerceAtLeast(0.0),
                storedCrystalRoots = obj.optDouble("storedCrystalRoots", 0.0).coerceAtLeast(0.0),
                storedBitShards = obj.optDouble("storedBitShards", 0.0).coerceAtLeast(0.0),
                totalHarvested = obj.optDouble("totalHarvested", 0.0).coerceAtLeast(0.0),
                quantumCores = obj.optLong("quantumCores", 0L).coerceAtLeast(0L),
                hardForkCount = obj.optLong("hardForkCount", 0L).coerceAtLeast(0L),
                currentBiomeTier = obj.optLong("currentBiomeTier", 0L).coerceIn(0L, 3L),
                bestCombo = obj.optLong("bestCombo", 0L).coerceAtLeast(0L),
                discoveredRelicsCount = obj.optLong("discoveredRelicsCount", 0L).coerceAtLeast(0L),
                autoSellEnabled = obj.optBoolean("autoSellEnabled", false),
                upgrades = upgradesMap
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveProgress(save: PlayerSave) {
        val upgradesJson = JSONObject()
        save.upgrades.forEach { (k, v) -> upgradesJson.put(k, v) }
        val obj = JSONObject().apply {
            put("displayName", save.displayName)
            put("cash", save.cash)
            put("lifetimeEarnings", save.lifetimeEarnings)
            put("totalEarningsAllTime", save.totalEarningsAllTime)
            put("storedCarrots", save.storedCarrots)
            put("storedCrystalRoots", save.storedCrystalRoots)
            put("storedBitShards", save.storedBitShards)
            put("totalHarvested", save.totalHarvested)
            put("quantumCores", save.quantumCores)
            put("hardForkCount", save.hardForkCount)
            put("currentBiomeTier", save.currentBiomeTier)
            put("bestCombo", save.bestCombo)
            put("discoveredRelicsCount", save.discoveredRelicsCount)
            put("autoSellEnabled", save.autoSellEnabled)
            put("upgrades", upgradesJson)
        }
        prefs.edit()
            .putString(KEY_SAVE, obj.toString())
            .putLong(KEY_LAST_SAVED_MS, System.currentTimeMillis())
            .apply()
    }

    fun loadLastSavedMs(): Long = prefs.getLong(KEY_LAST_SAVED_MS, 0L)

    fun loadRelics(): List<DiscoveredRelic> {
        val raw = prefs.getString(KEY_RELICS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val key = obj.optString("relicKey", "")
                    if (key.isNotBlank()) {
                        add(
                            DiscoveredRelic(
                                id = key,
                                relicKey = key,
                                title = obj.optString("title", "Reliquia"),
                                rarity = obj.optString("rarity", "RARO"),
                                bonusLabel = obj.optString("bonusLabel", "+15% Resa"),
                                bonusMultiplier = obj.optDouble("bonusMultiplier", 0.15),
                                foundEpoch = obj.optLong("foundEpoch", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRelics(relics: List<DiscoveredRelic>) {
        val arr = JSONArray()
        relics.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("relicKey", r.relicKey)
                    put("title", r.title)
                    put("rarity", r.rarity)
                    put("bonusLabel", r.bonusLabel)
                    put("bonusMultiplier", r.bonusMultiplier)
                    put("foundEpoch", r.foundEpoch)
                }
            )
        }
        prefs.edit().putString(KEY_RELICS, arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "bitharvest_guest_prefs"
        const val KEY_SAVE = "guest_player_save"
        const val KEY_RELICS = "guest_relics"
        const val KEY_LAST_SAVED_MS = "guest_last_saved_ms"
    }
}
