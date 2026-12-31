package ee.schimke.composeai.cli.simulator.desktop

import java.awt.AWTError
import java.awt.GraphicsEnvironment
import java.awt.HeadlessException

/**
 * Whether this process can open a window. [GraphicsEnvironment.isHeadless] only looks at
 * `java.awt.headless` and whether `DISPLAY` is set: a stale `DISPLAY` (common in Termux when
 * Termux:X11 is closed) still reports a display, and the first toolkit call then dies with an
 * `AWTError`. This probes the display once and treats an unreachable one as headless.
 */
internal object DisplayEnvironment {
  @Volatile private var availableOrNull: Boolean? = null

  val available: Boolean
    get() =
      availableOrNull
        ?: synchronized(this) {
          availableOrNull ?: probe().also { availableOrNull = it }
        }

  val headless: Boolean
    get() = !available

  /** Marks the JVM headless when the display cannot be reached, before any AWT code reads it. */
  fun prepare() {
    if (headless) System.setProperty("java.awt.headless", "true")
  }

  private fun probe(): Boolean {
    if (System.getProperty("java.awt.headless") == "true") return false
    return try {
      if (GraphicsEnvironment.isHeadless()) false
      else {
        // Forces the X11/Wayland connection the first toolkit call would make.
        GraphicsEnvironment.getLocalGraphicsEnvironment()
        true
      }
    } catch (_: AWTError) {
      false
    } catch (_: HeadlessException) {
      false
    } catch (_: Throwable) {
      false
    }
  }
}
