package com.honggezinezi.hoi4.game

import com.badlogic.gdx.Gdx
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * 原版资料库的数据读取器。
 *
 * 数据包由 tools/import_hoi4.py 从用户自备的《钢铁雄心4》文件中解析生成，
 * 以 gzip TSV 形式放在 assets/hoi4/ 下。只有打开资料库时才读取。
 */
data class Hoi4EventEntry(
    val id: String,
    val title: String,
    val desc: String,
    val options: List<String>,
    val source: String
)

data class Hoi4FocusEntry(
    val id: String,
    val name: String,
    val desc: String,
    val prereqs: List<String>,
    val exclusive: List<String>,
    val days: Int,
    val tags: List<String>,
    val tree: String,
    val source: String
)

data class Hoi4DecisionEntry(
    val id: String,
    val title: String,
    val desc: String,
    val category: String,
    val categoryName: String,
    val source: String
)

object Hoi4Library {
    private var eventsCache: List<Hoi4EventEntry>? = null
    private var focusesCache: List<Hoi4FocusEntry>? = null
    private var decisionsCache: List<Hoi4DecisionEntry>? = null

    fun loadEvents(): List<Hoi4EventEntry> {
        eventsCache?.let { return it }
        val list = ArrayList<Hoi4EventEntry>()
        for (cols in readTsv("hoi4/events.tsv.gz", 5)) {
            list.add(
                Hoi4EventEntry(
                    id = cols[0], title = cols[1], desc = cols[2],
                    options = if (cols[3].isBlank()) emptyList() else cols[3].split(" || ").filter { it.isNotBlank() },
                    source = cols[4]
                )
            )
        }
        eventsCache = list
        return list
    }

    fun loadFocuses(): List<Hoi4FocusEntry> {
        focusesCache?.let { return it }
        val list = ArrayList<Hoi4FocusEntry>()
        for (cols in readTsv("hoi4/focuses.tsv.gz", 9)) {
            list.add(
                Hoi4FocusEntry(
                    id = cols[0], name = cols[1], desc = cols[2],
                    prereqs = cols[3].split(",").filter { it.isNotBlank() },
                    exclusive = cols[4].split(",").filter { it.isNotBlank() },
                    days = cols[5].toIntOrNull() ?: 70,
                    tags = cols[6].split(",").filter { it.isNotBlank() },
                    tree = cols[7], source = cols[8]
                )
            )
        }
        focusesCache = list
        return list
    }

    fun loadDecisions(): List<Hoi4DecisionEntry> {
        decisionsCache?.let { return it }
        val list = ArrayList<Hoi4DecisionEntry>()
        for (cols in readTsv("hoi4/decisions.tsv.gz", 6)) {
            list.add(
                Hoi4DecisionEntry(
                    id = cols[0], title = cols[1], desc = cols[2],
                    category = cols[3], categoryName = cols[4], source = cols[5]
                )
            )
        }
        decisionsCache = list
        return list
    }

    private fun readTsv(path: String, columns: Int): List<List<String>> {
        val result = ArrayList<List<String>>()
        // 桌面构建时是 .tsv.gz；Android 打包时 AGP 会自动解压 .gz 资源，APK 内变成普通 .tsv
        val gzFile = Gdx.files.internal(path)
        val plainFile = Gdx.files.internal(path.removeSuffix(".gz"))
        val input: InputStream = when {
            gzFile.exists() -> GZIPInputStream(gzFile.read())
            plainFile.exists() -> plainFile.read()
            else -> return result
        }
        input.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                var headerRead = false
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!headerRead) {
                        headerRead = true
                        continue
                    }
                    if (line.isEmpty()) continue
                    val parts = line.split("\t")
                    val cols = ArrayList<String>(columns)
                    for (i in 0 until columns) cols.add(parts.getOrElse(i) { "" })
                    result.add(cols)
                }
            }
        }
        return result
    }
}
