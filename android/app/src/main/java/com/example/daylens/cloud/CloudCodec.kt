package com.example.daylens.cloud

import com.example.daylens.data.CloudDay
import com.example.daylens.data.AppRule
import com.example.daylens.data.Settings
import org.json.JSONArray
import org.json.JSONObject

internal object CloudCodec {
    fun day(date: String, data: CloudDay): JSONObject {
        val apps = JSONArray()
        data.apps.sortedWith(compareBy({ it.packageName }, { it.start })).forEach {
            apps.put(JSONObject().put("packageName", it.packageName).put("start", it.start)
                .put("end", it.end).put("beginsSession", it.beginsSession))
        }
        val screen = JSONArray()
        data.screen.sortedBy { it.start }.forEach { screen.put(JSONObject().put("start", it.start).put("end", it.end)) }
        val unlocks = JSONArray()
        data.unlocks.sortedBy { it.time }.forEach { unlocks.put(JSONObject().put("time", it.time)) }
        return JSONObject().put("day", date).put("apps", apps).put("screen", screen).put("unlocks", unlocks)
            .put("deleted", data.apps.isEmpty() && data.screen.isEmpty() && data.unlocks.isEmpty())
    }

    fun settings(settings: Settings, appRules: List<AppRule>): JSONObject {
        val rules = JSONArray()
        appRules.sortedBy { it.packageName }.forEach {
            rules.put(JSONObject().put("packageName", it.packageName).put("category", it.category ?: JSONObject.NULL))
        }
        return JSONObject().put("theme", settings.theme.name)
            .put("historyStart", settings.historyStart).put("lastSync", settings.lastSync)
            .put("appRules", rules)
    }
}
