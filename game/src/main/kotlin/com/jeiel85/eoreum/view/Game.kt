package com.jeiel85.eoreum.view

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector3
import com.jeiel85.eoreum.core.Phase
import com.jeiel85.eoreum.core.Run

/** The whole game, the same on a phone and in the window that its pictures are taken from. */
class Game(private val feel: Feel = Still) : ApplicationAdapter() {
    lateinit var kit: Kit; private set
    lateinit var field: Field; private set
    private lateinit var painter: IcePainter
    /** Set where time is given by hand (pictures): the length of a frame. */
    var tick = 0f
    /** A size of its own for pictures; the window's where it is 0. */
    var wide = 0
    var tall = 0

    override fun create() {
        kit = Kit(); painter = IcePainter(); begin(7)
        Gdx.input.inputProcessor = object : InputAdapter() {
            private val v = Vector3()
            private fun at(x: Int, y: Int): Vector3 { v.set(x.toFloat(), y.toFloat(), 0f); return field.cam.unproject(v) }
            override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean { if (pointer == 0) at(x, y).let { field.touch(it.x, it.y) }; return true }
            override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean { if (pointer == 0) at(x, y).let { field.drag(it.x, it.y) }; return true }
            override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean { if (pointer == 0) field.lift(); return true }
        }
    }
    fun begin(seed: Int) { if (::field.isInitialized) field.dispose(); field = Field(kit, painter, feel, Run(seed)); field.resize(if (wide > 0) wide else Gdx.graphics.width, if (tall > 0) tall else Gdx.graphics.height) }
    override fun resize(width: Int, height: Int) { if (wide == 0 && width > 0 && height > 0) field.resize(width, height) }
    override fun render() {
        field.step(if (tick > 0f) tick else Gdx.graphics.deltaTime.coerceAtMost(1f / 20)); field.draw()
        if (field.run.phase == Phase.CLEAR && field.since > 1.6f) { field.run.deck.take(field.run.offer().first()); field.run.next() }
    }
    override fun dispose() { field.dispose(); painter.dispose(); kit.dispose() }
}
