package cl.duoc.costostock.util

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.util.Base64

// Foto de la cámara -> JPEG -> Base64 (lo que espera POST /api/lotes en fotoBase64).
// ms-transacciones acepta hasta ~1,5 MB; la vista previa de la cámara pesa bastante menos.
fun bitmapABase64Jpeg(bitmap: Bitmap, calidad: Int = 80): String {
    val salida = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
    return Base64.getEncoder().encodeToString(salida.toByteArray())
}
