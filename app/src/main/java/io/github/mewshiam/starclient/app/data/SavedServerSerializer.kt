package io.github.mewshiam.starclient.app.data

import org.json.JSONArray
import org.json.JSONObject

object SavedServerSerializer {

    fun serialize(servers: List<SavedServer>): String {
        val jsonArray = JSONArray()
        for (server in servers) {
            val jsonObject = JSONObject().apply {
                put("id", server.id)
                put("name", server.name)
                put("host", server.host)
                put("port", server.port ?: JSONObject.NULL)
                put("nickname", server.nickname)
                put("password", server.password)
                put("lastConnectedAt", server.lastConnectedAt)
                put("isFavorite", server.isFavorite)
            }
            jsonArray.put(jsonObject)
        }
        return jsonArray.toString()
    }

    fun deserialize(jsonString: String?): List<SavedServer> {
        if (jsonString.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(jsonString)
            val list = ArrayList<SavedServer>(array.length())
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                list.add(
                    SavedServer(
                        id = item.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        name = item.optString("name", ""),
                        host = item.optString("host", ""),
                        port = if (item.isNull("port")) null else item.optInt("port", 9987),
                        nickname = item.optString("nickname", UserPreferences.DEFAULT_NICKNAME),
                        password = item.optString("password", ""),
                        lastConnectedAt = item.optLong("lastConnectedAt", 0L),
                        isFavorite = item.optBoolean("isFavorite", false),
                    ),
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
