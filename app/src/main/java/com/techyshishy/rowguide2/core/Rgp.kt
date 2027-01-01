package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Pattern
import com.techyshishy.rowguide2.model.Position

/** The contents of a `.rgp` file, with position and marks in separate-row terms. */
data class RgpFile(
    val name: String,
    val pattern: Pattern,
    val position: Position? = null,
    val marks: Marks = Marks(),
)

/** [message] is shown to the user as is. */
class RgpException(message: String) : Exception(message)

object Rgp {
    fun decode(bytes: ByteArray): RgpFile = TODO()
    fun encode(file: RgpFile): ByteArray = TODO()
    fun fileName(projectName: String): String = TODO()
}
