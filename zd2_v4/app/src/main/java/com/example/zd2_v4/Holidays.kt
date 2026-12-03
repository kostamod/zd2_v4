package com.example.zd2_v4

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter

object Holidays {
    data class Result(val task: Task, val fromNetwork: Boolean)

    // Постоянные даты для работы без сети.
    private val fixedDates = mapOf(
        MonthDay.of(1, 1) to "Новый год",
        MonthDay.of(1, 2) to "Новогодние каникулы",
        MonthDay.of(1, 3) to "Новогодние каникулы",
        MonthDay.of(1, 4) to "Новогодние каникулы",
        MonthDay.of(1, 5) to "Новогодние каникулы",
        MonthDay.of(1, 6) to "Новогодние каникулы",
        MonthDay.of(1, 7) to "Рождество",
        MonthDay.of(1, 8) to "Новогодние каникулы",
        MonthDay.of(2, 23) to "День защитника Отечества",
        MonthDay.of(3, 8) to "Международный женский день",
        MonthDay.of(5, 1) to "Праздник Весны и Труда",
        MonthDay.of(5, 9) to "День Победы",
        MonthDay.of(6, 12) to "День России",
        MonthDay.of(11, 4) to "День народного единства"
    )

    fun next(today: LocalDate = LocalDate.now()): Result {
        val online = runCatching { fromApi(today) }.getOrNull()
        if (online != null) return Result(online, true)

        val nearest = fixedDates.keys.map { monthDay ->
            val thisYear = monthDay.atYear(today.year)
            if (thisYear.isBefore(today)) monthDay.atYear(today.year + 1) else thisYear
        }.min()
        return Result(task(nearest, fixedDates.getValue(MonthDay.from(nearest))), false)
    }

    private fun fromApi(today: LocalDate): Task? {
        for (year in today.year..today.year + 1) {
            val connection = URL("https://nagerholidays.com/api/v4/Holidays/RU/$year")
                .openConnection() as HttpURLConnection
            connection.connectTimeout = 2500
            connection.readTimeout = 2500
            val data = try {
                JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            } finally {
                connection.disconnect()
            }
            var date: LocalDate? = null
            var name = ""
            for (i in 0 until data.length()) {
                val holiday = data.getJSONObject(i)
                val day = LocalDate.parse(holiday.getString("date"))
                if (!day.isBefore(today) && (date == null || day.isBefore(date))) {
                    date = day
                    name = fixedDates[MonthDay.from(day)] ?: holiday.getString("name")
                }
            }
            if (date != null) return task(date, name)
        }
        return null
    }

    private fun task(date: LocalDate, name: String): Task {
        val label = date.format(DateTimeFormatter.ofPattern("dd.MM"))
        return Task("holiday:$date", "$label $name")
    }
}
