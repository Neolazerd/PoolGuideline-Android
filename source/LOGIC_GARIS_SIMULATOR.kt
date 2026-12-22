// Logic garis simulator latihan, v4: pantulan + spin/english.
//
// Ini logic dari simulator mandiri kita (SimulatorActivity.kt),
// bukan hasil bongkaran PSH4XX.
//
// Yang bisa pantul di bantalan:
//   1. Garis bidik cue ball   : sampai 6x pantul (bisa diatur
//      3/6/9/12 lewat tombol Pantul di simulator). Setelah pantul
//      garis tetap dicek kena bola atau tidak, jadi bank shot
//      (kena bola setelah pantul bantalan) ikut terprediksi,
//      lengkap dengan bola hantunya.
//   2. Garis arah bola target : sampai 4x pantul, berhenti kalau
//      menabrak bola lain.
//   3. Garis defleksi cue ball: sampai 4x pantul, berhenti kalau
//      menabrak bola lain.
//
// Pantulannya geometri murni: sudut datang = sudut pantul
// terhadap normal bantalan. Spin sudah diperhitungkan secara
// sederhana: english (spinX -100..100) membelokkan arah pantul
// bantalan, follow/draw (spinY -100..100) mengubah arah
// defleksi cue ball. Belum memperhitungkan gesekan kain secara
// detail, dan garis belum berhenti di kantong.

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class Pt(val x: Float, val y: Float)

data class BallPos(val x: Float, val y: Float, val pocketed: Boolean = false)

/** Satu jalur garis: titik-titiknya berurutan, titik tengah = titik pantul. */
data class TracedPath(
    val points: List<Pt>,
    val bounces: Int,
    val hitTarget: BallPos?,   // bola yang ditabrak di ujung jalur, kalau ada
    val endDirX: Float,        // arah segmen terakhir (vektor satuan)
    val endDirY: Float
)

data class LinePrediction(
    val cuePath: TracedPath,          // jalur cue ball, termasuk pantulannya
    val ghost: Pt?,                   // bola hantu, kalau cue ball kena bola
    val target: BallPos?,
    val objectPath: TracedPath?,      // jalur bola target setelah kena
    val tangentPath: TracedPath?      // jalur defleksi cue ball, kalau ada
)

/**
 * Telusuri satu garis lurus yang bisa pantul di bantalan.
 *
 * Di tiap segmen dicari mana yang lebih dulu: menabrak bola
 * (jarak pusat-ke-pusat = 2*radius), menabrak bantalan, atau
 * kehabisan [maxLength]. Kalau bantalan duluan dan jatah
 * [maxBounces] masih ada, arahnya dipantulkan lalu ditelusuri lagi.
 */
fun tracePath(
    start: Pt,
    dirX: Float, dirY: Float,
    obstacles: List<BallPos>,
    radius: Float,
    left: Float, top: Float, right: Float, bottom: Float,
    maxBounces: Int,
    maxLength: Float,
    english: Float = 0f
): TracedPath {
    val points = mutableListOf(start)
    var pos = start
    var dx = dirX
    var dy = dirY
    var remaining = maxLength
    var bounces = 0
    var liveEnglish = english

    while (true) {
        // Bola terdekat yang ditabrak segmen ini.
        var bestT = Float.MAX_VALUE
        var bestBall: BallPos? = null
        for (b in obstacles) {
            if (b.pocketed) continue
            val ox = b.x - pos.x
            val oy = b.y - pos.y
            val tca = ox * dx + oy * dy
            if (tca <= 0f) continue
            val d2 = ox * ox + oy * oy - tca * tca
            val rr = 2 * radius
            if (d2 > rr * rr) continue
            val t = tca - sqrt(rr * rr - d2)
            if (t > 0.001f && t < bestT) {
                bestT = t
                bestBall = b
            }
        }

        // Bantalan terdekat yang ditabrak segmen ini.
        // Pusat bola berhenti di batas meja dikurangi radius.
        var tWall = Float.MAX_VALUE
        var nx = 0f
        var ny = 0f
        if (dx > 0f) { val t = (right - radius - pos.x) / dx;  if (t < tWall) { tWall = t; nx = -1f; ny = 0f } }
        if (dx < 0f) { val t = (left + radius - pos.x) / dx;   if (t < tWall) { tWall = t; nx = 1f;  ny = 0f } }
        if (dy > 0f) { val t = (bottom - radius - pos.y) / dy; if (t < tWall) { tWall = t; nx = 0f;  ny = -1f } }
        if (dy < 0f) { val t = (top + radius - pos.y) / dy;    if (t < tWall) { tWall = t; nx = 0f;  ny = 1f } }
        tWall = max(0f, tWall)

        val bb = bestBall
        if (bb != null && bestT <= tWall && bestT <= remaining) {
            points.add(Pt(pos.x + dx * bestT, pos.y + dy * bestT))
            return TracedPath(points, bounces, bb, dx, dy)
        }
        if (remaining <= tWall) {
            points.add(Pt(pos.x + dx * remaining, pos.y + dy * remaining))
            return TracedPath(points, bounces, null, dx, dy)
        }

        // Kena bantalan.
        val end = Pt(pos.x + dx * tWall, pos.y + dy * tWall)
        if (hypot(end.x - points.last().x, end.y - points.last().y) > 0.05f) {
            points.add(end)
        }
        remaining -= tWall
        if (bounces >= maxBounces) {
            return TracedPath(points, bounces, null, dx, dy)
        }

        // Pantulkan: balik komponen arah yang searah normal bantalan.
        val dn = dx * nx + dy * ny
        dx -= 2 * dn * nx
        dy -= 2 * dn * ny
        // English membelokkan arah pantul, lalu meluruh tiap pantul.
        // Rumus yang sama dipakai fisika simulator, jadi garis
        // prediksi sama dengan jalur bola sebenarnya.
        if (liveEnglish != 0f) {
            val a = liveEnglish / 100f * 0.35f * (nx - ny)
            val c = cos(a)
            val sn = sin(a)
            val ndx = dx * c - dy * sn
            val ndy = dx * sn + dy * c
            dx = ndx
            dy = ndy
            liveEnglish *= 0.65f
        }
        bounces++
        // Geser sedikit menjauhi bantalan supaya segmen berikutnya
        // tidak langsung dianggap menabrak bantalan yang sama.
        pos = Pt(end.x + dx * 0.01f, end.y + dy * 0.01f)
        remaining -= 0.01f
    }
}

/**
 * Prediksi lengkap dari satu bidikan.
 *
 * @param angle sudut bidik cue ball (radian)
 * @param left/top/right/bottom batas area main meja
 */
fun predictLine(
    cue: BallPos,
    balls: List<BallPos>,
    angle: Float,
    radius: Float,
    left: Float, top: Float, right: Float, bottom: Float,
    maxCueBounces: Int = 6,
    maxObjectBounces: Int = 4,
    maxTangentBounces: Int = 4,
    spinX: Int = 0,   // english kiri -100 .. kanan +100
    spinY: Int = 0    // draw -100 .. stun 0 .. follow +100
): LinePrediction {
    val cuePath = tracePath(
        Pt(cue.x, cue.y), cos(angle), sin(angle), balls,
        radius, left, top, right, bottom,
        maxBounces = maxCueBounces, maxLength = 850f * (maxCueBounces + 1),
        english = spinX.toFloat()
    )
    val target = cuePath.hitTarget
        ?: return LinePrediction(cuePath, null, null, null, null)

    // Bola hantu = ujung jalur cue ball. Arah datangnya adalah
    // arah segmen terakhir, jadi bank shot tetap benar.
    val ghost = cuePath.points.last()
    var ox = target.x - ghost.x
    var oy = target.y - ghost.y
    val olen = max(1f, hypot(ox, oy))
    ox /= olen; oy /= olen

    val others = balls.filter { it !== target }
    val objectPath = tracePath(
        Pt(target.x, target.y), ox, oy, others,
        radius, left, top, right, bottom,
        maxBounces = maxObjectBounces, maxLength = 850f * (maxObjectBounces + 1)
    )

    // Defleksi cue ball: sisa arah datang setelah komponen
    // searah bola target dibuang (tegak lurus arah target),
    // ditambah komponen follow/draw searah arah datang.
    // Follow penuh tembakan lurus = lanjut maju, draw penuh =
    // mundur, stun = murni garis tangent.
    val dot = cuePath.endDirX * ox + cuePath.endDirY * oy
    val follow = spinY / 100f * 0.85f
    var tx = (cuePath.endDirX - dot * ox) + cuePath.endDirX * follow
    var ty = (cuePath.endDirY - dot * oy) + cuePath.endDirY * follow
    val tl = hypot(tx, ty)
    var engLeft = spinX.toFloat()
    repeat(cuePath.bounces) { engLeft *= 0.65f }
    val tangentPath = if (tl > 0.05f) {
        tx /= tl; ty /= tl
        tracePath(
            ghost, tx, ty, others,
            radius, left, top, right, bottom,
            maxBounces = maxTangentBounces, maxLength = 700f * (maxTangentBounces + 1),
            english = engLeft
        )
    } else null

    return LinePrediction(cuePath, ghost, target, objectPath, tangentPath)
}

// Cara menggambarnya: untuk tiap TracedPath, gambar garis dari
// points[i] ke points[i+1] untuk semua i. Titik-titik tengahnya
// adalah titik pantul di bantalan. Panah di ujung memakai
// (endDirX, endDirY). Lingkaran bola hantu digambar di ghost
// dengan radius bola.
