package com.jeiel85.eoreum.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.eoreum.core.Glacier
import com.jeiel85.eoreum.core.Kind
import com.jeiel85.eoreum.core.Piece
import com.jeiel85.eoreum.core.Rules.COLS

/** The cells of a glacier, or of a piece of one, as a small picture for the shader. */
class Sheet(rows: Int, /** Rows of old ice above row 0: the mountain that the glacier hangs from. */ private val above: Int = 0) : Disposable {
    val rows = rows + above
    private val map = Pixmap(COLS, this.rows, Pixmap.Format.RGBA8888).also { it.blending = Pixmap.Blending.None }
    val texture = Texture(map).also { it.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest) }

    fun put(c: Int, r: Int, kind: Kind, whole: Float, struck: Float) {
        if (kind == Kind.NONE) map.setColor(0f, 0f, 0f, 0f) else map.setColor(kind.ordinal * 40 / 255f, whole, struck, 1f)
        map.drawPixel(c, r)
    }
    fun of(g: Glacier, struck: FloatArray) {
        for (r in 0 until above) for (c in 0 until COLS) put(c, r, Kind.DEEP, 1f, 0f)
        for (i in g.kind.indices) put(i % COLS, i / COLS + above, g.kind[i], if (g.kind[i].breaks) g.hp[i] / g.full[i] else 1f, struck[i].coerceIn(0f, 1f))
        texture.draw(map, 0, 0)
    }
    fun of(p: Piece) {
        map.setColor(0f, 0f, 0f, 0f); map.fill()
        for ((n, i) in p.cells.withIndex()) put(i % COLS, i / COLS, p.kinds[n], 1f, 0f)
        texture.draw(map, 0, 0)
    }
    override fun dispose() { texture.dispose(); map.dispose() }
}

/** Draws ice. */
class IcePainter : Disposable {
    private val facet = Texture(Gdx.files.internal("gfx/facet.png"), Pixmap.Format.RGBA8888, true).also { it.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat); it.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear) }
    private val shader = ShaderProgram(Gdx.files.internal("shaders/ice.vert"), Gdx.files.internal("shaders/ice.frag")).also { check(it.isCompiled) { it.log } }
    private val quad = Mesh(false, 4, 6, VertexAttribute.Position().let { VertexAttribute(it.usage, 2, it.alias) }, VertexAttribute.TexCoords(0)).also { it.setIndices(shortArrayOf(0, 1, 2, 2, 3, 0)) }
    private val v = FloatArray(16)

    /** Rows `from` until `to` of a sheet; row 0 has its upper edge at height `top` (y up), all of it turned by `turn` degrees about `cx`, `cy`. */
    fun draw(proj: Matrix4, sheet: Sheet, top: Float, from: Float, to: Float, px: Float, time: Float, light: Float, dx: Float = 0f, turn: Float = 0f, cx: Float = 0f, cy: Float = 0f) {
        val s = MathUtils.sinDeg(turn); val k = MathUtils.cosDeg(turn)
        fun corner(n: Int, c: Float, r: Float) { val x = c + dx - cx; val y = top - r - cy; v[n * 4] = cx + x * k - y * s; v[n * 4 + 1] = cy + x * s + y * k; v[n * 4 + 2] = c; v[n * 4 + 3] = r }
        corner(0, -.3f, to + .3f); corner(1, COLS + .3f, to + .3f); corner(2, COLS + .3f, from); corner(3, -.3f, from)
        quad.setVertices(v)
        Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFuncSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_projTrans", proj); facet.bind(1); sheet.texture.bind(0)
        shader.setUniformi("u_cells", 0); shader.setUniformi("u_facet", 1); shader.setUniformf("u_size", COLS.toFloat(), sheet.rows.toFloat())
        shader.setUniformf("u_px", px); shader.setUniformf("u_time", time); shader.setUniformf("u_light", light)
        quad.render(shader, GL20.GL_TRIANGLES)
    }
    override fun dispose() { facet.dispose(); shader.dispose(); quad.dispose() }
}
