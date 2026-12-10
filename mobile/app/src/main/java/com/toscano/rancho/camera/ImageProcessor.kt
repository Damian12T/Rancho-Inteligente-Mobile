package com.toscano.rancho.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Prepara la fotografía de la confronta antes de enviarla:
 * corrige la orientación EXIF, conserva la proporción, limita el lado mayor a 1280 px
 * y la comprime como JPEG (calidad 80) en el almacenamiento privado temporal.
 */
object ImageProcessor {

    private const val LADO_MAXIMO = 1280
    private const val CALIDAD_JPEG = 80
    private const val CARPETA = "confronta"
    private const val HORAS_CADUCIDAD = 24

    data class Foto(val archivo: File, val ancho: Int, val alto: Int) {
        val kilobytes: Long get() = (archivo.length() + 1023) / 1024
    }

    fun carpetaTemporal(context: Context): File =
        File(context.cacheDir, CARPETA).apply { if (!exists()) mkdirs() }

    /** Archivo vacío donde CameraX escribe la captura original. */
    fun nuevoArchivoCaptura(context: Context): File =
        File(carpetaTemporal(context), "captura_${System.currentTimeMillis()}.jpg")

    suspend fun procesar(context: Context, origen: Uri): Foto = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        fun abrir(): InputStream = resolver.openInputStream(origen)
            ?: throw IllegalStateException("No se pudo abrir la imagen")

        // 1. Dimensiones sin cargar la imagen completa en memoria.
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        abrir().use { BitmapFactory.decodeStream(it, null, limites) }
        if (limites.outWidth <= 0 || limites.outHeight <= 0) throw IllegalStateException("Imagen no válida")

        // 2. Decodificación reducida (potencias de 2) cercana al tamaño final.
        var muestreo = 1
        while (maxOf(limites.outWidth, limites.outHeight) / (muestreo * 2) >= LADO_MAXIMO) muestreo *= 2
        val opciones = BitmapFactory.Options().apply { inSampleSize = muestreo }
        var bitmap = abrir().use { BitmapFactory.decodeStream(it, null, opciones) }
            ?: throw IllegalStateException("No se pudo decodificar la imagen")

        // 3. Orientación EXIF.
        val orientacion = try {
            abrir().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        bitmap = rotar(bitmap, orientacion)

        // 4. Escala final manteniendo la proporción.
        val mayor = maxOf(bitmap.width, bitmap.height)
        if (mayor > LADO_MAXIMO) {
            val factor = LADO_MAXIMO.toFloat() / mayor
            val escalado = Bitmap.createScaledBitmap(
                bitmap, (bitmap.width * factor).toInt(), (bitmap.height * factor).toInt(), true
            )
            if (escalado != bitmap) bitmap.recycle()
            bitmap = escalado
        }

        // 5. JPEG privado.
        val destino = File(carpetaTemporal(context), "confronta_${System.currentTimeMillis()}.jpg")
        FileOutputStream(destino).use { bitmap.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPEG, it) }
        val resultado = Foto(destino, bitmap.width, bitmap.height)
        bitmap.recycle()
        resultado
    }

    suspend fun procesar(context: Context, origen: File): Foto {
        val foto = procesar(context, Uri.fromFile(origen))
        origen.delete()
        return foto
    }

    /** Vista previa reducida y bien orientada de una captura, para revisarla antes de usarla. */
    suspend fun miniatura(archivo: File, ladoMaximo: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(archivo.absolutePath, limites)
            var muestreo = 1
            while (maxOf(limites.outWidth, limites.outHeight) / (muestreo * 2) >= ladoMaximo) muestreo *= 2
            val bitmap = BitmapFactory.decodeFile(archivo.absolutePath, BitmapFactory.Options().apply { inSampleSize = muestreo })
                ?: return@withContext null
            val orientacion = ExifInterface(archivo.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            rotar(bitmap, orientacion)
        } catch (e: Exception) {
            null
        }
    }

    private fun rotar(bitmap: Bitmap, orientacion: Int): Bitmap {
        val m = Matrix()
        when (orientacion) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return bitmap
        }
        val rotado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        if (rotado != bitmap) bitmap.recycle()
        return rotado
    }

    /** Elimina capturas que quedaron de sesiones anteriores (más de 24 horas). */
    fun limpiarTemporalesAntiguos(context: Context) {
        val limite = System.currentTimeMillis() - HORAS_CADUCIDAD * 3_600_000L
        File(context.cacheDir, CARPETA).listFiles()?.forEach { if (it.lastModified() < limite) it.delete() }
    }

    /** Elimina todas las fotografías temporales (cuando ningún pedido puede estar usándolas). */
    fun limpiarTemporales(context: Context) {
        File(context.cacheDir, CARPETA).listFiles()?.forEach { it.delete() }
    }
}
