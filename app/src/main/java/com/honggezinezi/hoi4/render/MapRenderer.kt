package com.honggezinezi.hoi4.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.EarClippingTriangulator
import com.honggezinezi.hoi4.game.GameEngine
import com.honggezinezi.hoi4.game.Province
import com.honggezinezi.hoi4.ui.Fonts
import com.honggezinezi.hoi4.ui.UiKit
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class MapRenderer(
    private val fonts: Fonts,
    private val ui: UiKit,
    provinces: List<Province>
) {
    private val shapes = ShapeRenderer()
    private val triangulator = EarClippingTriangulator()
    private val triangles = HashMap<Int, FloatArray>()
    private val provinceWidths = HashMap<Int, Float>()
    private val provinceHeights = HashMap<Int, Float>()
    private val layout = GlyphLayout()
    private val textShare = GlyphLayout()

    private val borderColor = Color(0.04f, 0.05f, 0.06f, 0.85f)
    private val labelColor = Color(0.96f, 0.95f, 0.90f, 1f)
    private val shadowColor = Color(0f, 0f, 0f, 0.8f)
    private val moveColor = Color(0.95f, 0.86f, 0.45f, 0.9f)
    private val selectColor = Color(1f, 0.90f, 0.55f, 0.95f)
    private val selectOverlay = Color(1f, 0.85f, 0.35f, 0.10f)

    init {
        for (p in provinces) {
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (poly in p.polygons) {
                var i = 0
                while (i < poly.size) {
                    val x = poly[i]
                    val y = poly[i + 1]
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    i += 2
                }
            }
            provinceWidths[p.id] = maxX - minX
            provinceHeights[p.id] = maxY - minY
            val out = ArrayList<Float>()
            for (poly in p.polygons) {
                val idx = triangulator.computeTriangles(poly, 0, poly.size)
                for (k in 0 until idx.size) {
                    val vi = idx[k].toInt()
                    out.add(poly[vi * 2])
                    out.add(poly[vi * 2 + 1])
                }
            }
            triangles[p.id] = out.toFloatArray()
        }
    }

    private data class Counter(
        val owner: String,
        val infantry: Int,
        val armor: Int,
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float
    )

    fun render(
        engine: GameEngine,
        camera: OrthographicCamera,
        batch: SpriteBatch,
        selectedId: Int?,
        fitZoom: Float = 1f
    ) {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        drawBackground(batch, camera)

        // ---- 半透明国家颜色覆盖 + 选中高亮 + 部队牌底板
        shapes.setProjectionMatrix(camera.combined)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (p in engine.provinces) {
            val c = engine.countries[p.controller]?.color ?: Color.GRAY
            shapes.setColor(
                min(1f, c.r * 1.08f), min(1f, c.g * 1.08f), min(1f, c.b * 1.08f), 0.74f
            )
            drawTriangles(p.id)
        }
        if (selectedId != null) {
            shapes.setColor(selectOverlay)
            drawTriangles(selectedId)
        }
        val counters = buildCounters(engine)
        for (ct in counters) {
            shapes.setColor(0.02f, 0.03f, 0.04f, 0.92f)
            shapes.rect(ct.x - ct.w / 2f - 1.5f, ct.y - ct.h / 2f - 1.5f, ct.w + 3f, ct.h + 3f)
        }
        shapes.end()

        // ---- 边界、选中框、行军线
        shapes.begin(ShapeRenderer.ShapeType.Line)
        Gdx.gl.glLineWidth(1.6f)
        shapes.setColor(borderColor)
        for (p in engine.provinces) {
            for (poly in p.polygons) drawPolygon(poly)
        }
        if (selectedId != null) {
            shapes.setColor(selectColor)
            Gdx.gl.glLineWidth(2.2f)
            for (poly in engine.provinces[selectedId].polygons) drawPolygon(poly)
        }
        shapes.setColor(moveColor)
        Gdx.gl.glLineWidth(1.6f)
        val seen = HashSet<Long>()
        for (d in engine.divisions) {
            if (d.owner != engine.playerTag || !d.isAlive) continue
            val nextId = if (d.battleTarget != -1) d.battleTarget else d.path.firstOrNull() ?: continue
            val key = d.province.toLong() * 1000L + nextId
            if (!seen.add(key)) continue
            val a = engine.provinces[d.province]
            val b = engine.provinces[nextId]
            shapes.line(a.cx, a.cy, b.cx, b.cy)
            shapes.circle(b.cx, b.cy, 6f, 14)
        }
        shapes.end()

        // ---- 文字与图标
        batch.setProjectionMatrix(camera.combined)
        batch.begin()
        for (p in engine.provinces) {
            layout.setText(fonts.mapName, p.name)
            val bw = provinceWidths[p.id] ?: 100f
            val bh = provinceHeights[p.id] ?: 60f
            // 缩小时只显示重要省份（胜利点>=10），放大后显示所有放得下的省份；选中省份始终显示
            val fits = layout.width <= bw * 1.15f && layout.height <= bh * 1.5f
            val isCapital = engine.countries.values.any {
                it.alive && it.capitalProvinceId == p.id
            }
            val important = p.victoryPoints >= 10 || isCapital
            // 放大后才显示所有放得下的名字；缩小时只显示首都和重要胜利点，避免 150 省标签挤成一团。
            val zoomedIn = camera.zoom < fitZoom * 0.82f
            val show = p.id == selectedId || (fits && (important || zoomedIn))
            if (!show) continue
            fonts.mapName.setColor(shadowColor)
            val tx = p.cx - layout.width / 2f
            val ty = p.cy + 25f
            fonts.mapName.draw(batch, layout, tx + 1.2f, ty - 1.2f)
            fonts.mapName.setColor(labelColor)
            fonts.mapName.draw(batch, layout, tx, ty)
        }

        batch.setColor(1f, 1f, 1f, 1f)
        for (ct in counters) {
            val armorOnly = ct.infantry == 0 && ct.armor > 0
            batch.draw(
                if (armorOnly) ui.counterArmor else ui.counterInfantry,
                ct.x - ct.w / 2f, ct.y - ct.h / 2f, ct.w, ct.h
            )
        }
        for (ct in counters) {
            val col = engine.countries[ct.owner]?.color ?: Color.GRAY
            val ir = min(1f, col.r * 1.35f + 0.12f)
            val ig = min(1f, col.g * 1.35f + 0.12f)
            val ib = min(1f, col.b * 1.35f + 0.12f)
            var curX = ct.x - ct.w / 2f + 4f
            if (ct.infantry > 0) {
                batch.setColor(ir, ig, ib, 1f)
                batch.draw(ui.infantryIcon, curX, ct.y - 7.5f, 15f, 15f)
                fonts.map.setColor(Color.WHITE)
                textShare.setText(fonts.map, ct.infantry.toString())
                fonts.map.draw(
                    batch, textShare,
                    curX + 16f,
                    ct.y + textShare.height / 2f
                )
                curX += 34f
            }
            if (ct.armor > 0) {
                batch.setColor(ir, ig, ib, 1f)
                batch.draw(ui.armorIcon, curX, ct.y - 7.5f, 15f, 15f)
                fonts.map.setColor(Color.WHITE)
                textShare.setText(fonts.map, ct.armor.toString())
                fonts.map.draw(
                    batch, textShare,
                    curX + 16f,
                    ct.y + textShare.height / 2f
                )
            }
        }

        // 战斗标记贴图
        batch.setColor(1f, 1f, 1f, 1f)
        for (b in engine.battles) {
            val p = engine.provinces[b.targetProvince]
            val pulse = 30f + 2f * kotlin.math.sin(
                (System.currentTimeMillis() % 800L) / 800.0 * 6.283
            ).toFloat()
            batch.draw(ui.battleIcon, p.cx - pulse / 2f, p.cy + 44f, pulse, pulse)
        }
        batch.end()
    }

    private fun drawBackground(batch: SpriteBatch, camera: OrthographicCamera) {
        val viewW = camera.viewportWidth * camera.zoom
        val viewH = camera.viewportHeight * camera.zoom
        val left = camera.position.x - viewW / 2f
        val bottom = camera.position.y - viewH / 2f
        val tile = 256f
        batch.setProjectionMatrix(camera.combined)
        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        var x = floor(left / tile) * tile
        while (x < left + viewW + tile) {
            var y = floor(bottom / tile) * tile
            while (y < bottom + viewH + tile) {
                batch.draw(ui.oceanTexture, x, y, tile, tile)
                y += tile
            }
            x += tile
        }
        batch.draw(ui.terrainMapTexture, 0f, 0f, 1000f, 640f)
        batch.end()
    }

    private fun buildCounters(engine: GameEngine): List<Counter> {
        val grouped = LinkedHashMap<Pair<Int, String>, IntArray>()
        for (d in engine.divisions) {
            if (!d.isAlive) continue
            val key = Pair(d.province, d.owner)
            val counts = grouped.getOrPut(key) { IntArray(2) }
            if (d.type == com.honggezinezi.hoi4.game.UnitType.INF) counts[0]++ else counts[1]++
        }
        val byProvince = HashMap<Int, MutableList<Pair<String, IntArray>>>()
        for ((key, counts) in grouped) {
            byProvince.getOrPut(key.first) { mutableListOf() }.add(Pair(key.second, counts))
        }
        val result = mutableListOf<Counter>()
        for ((pid, list) in byProvince) {
            val p = engine.provinces[pid]
            list.sortBy { it.first }
            var row = 0
            for ((owner, counts) in list) {
                val inf = counts[0]
                val arm = counts[1]
                val w = 6f + (if (inf > 0) 34f else 0f) + (if (arm > 0) 34f else 0f)
                val h = 18f
                result.add(Counter(owner, inf, arm, p.cx, p.cy - 6f - row * 20f, w, h))
                row++
            }
        }
        return result
    }

    private fun drawTriangles(id: Int) {
        val t = triangles[id] ?: return
        var i = 0
        while (i + 5 < t.size) {
            shapes.triangle(t[i], t[i + 1], t[i + 2], t[i + 3], t[i + 4], t[i + 5])
            i += 6
        }
    }

    private fun drawPolygon(poly: FloatArray) {
        var j = poly.size - 2
        var i = 0
        while (i < poly.size) {
            shapes.line(poly[j], poly[j + 1], poly[i], poly[i + 1])
            j = i
            i += 2
        }
    }

    fun dispose() {
        shapes.dispose()
    }
}
