package com.augi.kyutreminder.sync

import android.content.Context
import com.augi.kyutreminder.data.Reminder
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Sync straight from Google Calendar API, signed in with my
// personal account. This is the primary path now. The phone
// calendar provider path in CalendarSync stays as fallback
// when I am not signed in.
//
// Why: the provider path depended on Google delivering the
// calendar into phone storage, which took minutes and
// sometimes never showed the calendar to the app at all.
// Here the app asks Google directly.
object GoogleCalendarSync {

    private const val API_BASE = "https://www.googleapis.com/calendar/v3"
    private const val WINDOW_DAYS = 60L
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

    // One HTTP answer from Google.
    private data class HttpResult(val code: Int, val body: String)

    // Full API sync. Gets a token, finds the Kyut Reminders
    // calendar, reads the next 60 days of events, then hands
    // them to the shared import in CalendarSync.
    suspend fun sync(context: Context): CalendarSync.SyncResult =
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            when (val tokenResult = GoogleAuth.authorize(appContext)) {
                is GoogleAuth.TokenResult.Ready -> {
                    // Save the email the first time Google
                    // returns it, so Settings can show it.
                    val email = tokenResult.email
                    if (email != null && GoogleAuth.signedInEmail(appContext) == null) {
                        GoogleAuth.saveSignedInEmail(appContext, email)
                    }
                    syncWithToken(appContext, tokenResult.accessToken)
                }
                is GoogleAuth.TokenResult.NeedsResolution -> {
                    // Approval expired or was revoked. Forget
                    // the sign in so Settings asks me to sign
                    // in again, and fall back to the provider
                    // for this run.
                    GoogleAuth.clearSignedIn(appContext)
                    CalendarSync.syncFromProvider(appContext)
                        .copy(needsSignIn = true)
                }
                is GoogleAuth.TokenResult.Failed -> {
                    // No token, no API sync. Provider fallback
                    // still covers manual and old reminders.
                    CalendarSync.syncFromProvider(appContext)
                        .copy(needsSignIn = true)
                }
            }
        }

    private suspend fun syncWithToken(
        context: Context,
        accessToken: String
    ): CalendarSync.SyncResult {
        val calendar = findCalendar(context, accessToken)
        if (calendar == null) {
            // Signed in, but no Kyut Reminders calendar on
            // this account. Either kyut has not created it
            // yet, or I signed in with the wrong account.
            CalendarSync.saveSyncState(context, null, false)
            return CalendarSync.SyncResult(
                permissionGranted = true,
                calendarFound = false,
                calendarName = null,
                imported = 0,
                updated = 0,
                removed = 0,
                source = "google"
            )
        }
        val events = readEvents(context, accessToken, calendar.first)
            ?: return CalendarSync.SyncResult(
                permissionGranted = true,
                calendarFound = true,
                calendarName = calendar.second,
                imported = 0,
                updated = 0,
                removed = 0,
                source = "google",
                needsSignIn = !GoogleAuth.isSignedIn(context)
            )
        return CalendarSync.importEvents(context, events, calendar.second, true)
            .copy(source = "google")
    }

    // Finds the Kyut Reminders calendar id and name on the
    // signed in account. Also saves the account email when
    // it is still unknown. The primary calendar id is the
    // account email, so the list tells us who signed in.
    private fun findCalendar(
        context: Context,
        accessToken: String
    ): Pair<String, String>? {
        val result = get(context, accessToken, API_BASE + "/users/me/calendarList")
            ?: return null
        if (result.code != 200) return null
        return try {
            val items = JSONObject(result.body).optJSONArray("items")
                ?: return null
            var found: Pair<String, String>? = null
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val summary = item.optString("summary")
                if (item.optBoolean("primary", false) && id.contains("@")) {
                    if (GoogleAuth.signedInEmail(context) == null) {
                        GoogleAuth.saveSignedInEmail(context, id)
                    }
                }
                if (summary == CalendarSync.CALENDAR_NAME && id.isNotEmpty()) {
                    found = id to summary
                }
            }
            found
        } catch (e: Exception) {
            null
        }
    }

    // Reads events for the next 60 days. singleEvents true
    // expands repeating events into single dates, which is
    // what alarms need. Returns null when Google refuses,
    // so sync does not delete local rows by mistake.
    private fun readEvents(
        context: Context,
        accessToken: String,
        calendarId: String
    ): List<Reminder>? {
        val now = System.currentTimeMillis()
        val timeMin = rfc3339(now)
        val timeMax = rfc3339(now + WINDOW_DAYS * DAY_MILLIS)
        val reminders = ArrayList<Reminder>()
        var pageToken: String? = null
        // Follow pages until Google stops giving a next page.
        // The loop cap stops a bad response from spinning.
        var pages = 0
        do {
            val url = StringBuilder()
                .append(API_BASE)
                .append("/calendars/")
                .append(encode(calendarId))
                .append("/events?singleEvents=true&orderBy=startTime")
                .append("&timeMin=").append(encode(timeMin))
                .append("&timeMax=").append(encode(timeMax))
                .append("&maxResults=250")
            if (pageToken != null) {
                url.append("&pageToken=").append(encode(pageToken))
            }
            val result = get(context, accessToken, url.toString()) ?: return null
            if (result.code != 200) return null
            try {
                val json = JSONObject(result.body)
                val items = json.optJSONArray("items")
                if (items != null) {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        parseEvent(item)?.let { reminders.add(it) }
                    }
                }
                pageToken = json.optString("nextPageToken").ifEmpty { null }
            } catch (e: Exception) {
                return null
            }
            pages++
        } while (pageToken != null && pages < 10)
        return reminders
    }

    // Turns one Google event into a Reminder, or null when
    // it has no title or no usable start time.
    private fun parseEvent(item: JSONObject): Reminder? {
        if (item.optString("status") == "cancelled") return null
        val eventId = item.optString("id")
        val title = item.optString("summary").trim()
        if (eventId.isEmpty() || title.isEmpty()) return null
        val start = item.optJSONObject("start") ?: return null
        val begin = parseStart(start) ?: return null
        val parsed = CalendarSync.parseDescription(item.optString("description"))
        return Reminder(
            title = title,
            detail = parsed.detail,
            dueAtMillis = begin,
            category = parsed.category,
            alarmStyle = parsed.style,
            // Same format as the provider path, so the shared
            // import, tombstones, and duplicate guard work
            // for both. The begin time keeps repeating event
            // dates separate.
            sourceEventId = eventId + "_" + begin.toString()
        )
    }

    // Event start can be a dateTime with offset, or a plain
    // date for all day events. All day alarms at 9 AM local.
    private fun parseStart(start: JSONObject): Long? {
        val dateTime = start.optString("dateTime")
        if (dateTime.isNotEmpty()) {
            return try {
                OffsetDateTime.parse(dateTime).toInstant().toEpochMilli()
            } catch (e: Exception) {
                null
            }
        }
        val date = start.optString("date")
        if (date.isNotEmpty()) {
            return try {
                val localDate = LocalDate.parse(date)
                val calendar = Calendar.getInstance()
                calendar.set(
                    localDate.year,
                    localDate.monthValue - 1,
                    localDate.dayOfMonth,
                    9, 0, 0
                )
                calendar.set(Calendar.MILLISECOND, 0)
                calendar.timeInMillis
            } catch (e: Exception) {
                null
            }
        }
        return null
    }

    // Deletes the Google event behind a removed synced
    // task. Needs the calendar id, so it looks it up first.
    // Returns true when Google confirms the delete, or the
    // event was already gone.
    suspend fun deleteEvent(context: Context, sourceEventId: String): Boolean =
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val tokenResult = GoogleAuth.authorize(appContext)
            if (tokenResult !is GoogleAuth.TokenResult.Ready) {
                return@withContext false
            }
            val calendar = findCalendar(appContext, tokenResult.accessToken)
                ?: return@withContext false
            // Source id format is eventId_beginMillis. Google
            // event ids can contain underscores, so split at
            // the last one, before the begin time.
            val eventId = sourceEventId.substringBeforeLast("_")
            if (eventId.isEmpty()) return@withContext false
            val url = API_BASE + "/calendars/" + encode(calendar.first) +
                "/events/" + encode(eventId)
            val result = request(
                appContext, tokenResult.accessToken, "DELETE", url
            ) ?: return@withContext false
            // 204 deleted, 404 or 410 already gone. Both mean
            // the event will not come back.
            result.code == 204 || result.code == 404 || result.code == 410
        }

    private fun get(
        context: Context,
        accessToken: String,
        url: String
    ): HttpResult? {
        return request(context, accessToken, "GET", url)
    }

    // One HTTP call with the bearer token. A 401 means the
    // token or grant is dead. Clear both, so Settings asks
    // me to sign in again instead of failing quietly.
    private fun request(
        context: Context,
        accessToken: String,
        method: String,
        url: String
    ): HttpResult? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Authorization", "Bearer " + accessToken)
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = if (stream == null) {
                ""
            } else {
                BufferedReader(InputStreamReader(stream)).use { it.readText() }
            }
            if (code == 401) {
                GoogleAuth.clearToken(context, accessToken)
                GoogleAuth.clearSignedIn(context)
            }
            HttpResult(code, body)
        } catch (e: Exception) {
            // Offline or Wi-Fi dropped. Sync retries later.
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun encode(value: String): String {
        return URLEncoder.encode(value, "UTF-8")
    }

    // Google wants RFC3339 times, like 2027-01-02T11:37:00+08:00.
    private fun rfc3339(millis: Long): String {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
        return java.time.Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }
}
