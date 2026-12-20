package com.fitcrat.app.video

import com.fitcrat.app.i18n.tr
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Compartilhar e salvar o vídeo gerado. */
object VideoExport {

    private fun uri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun sendIntent(context: Context, file: File) = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri(context, file))
        putExtra(Intent.EXTRA_TEXT, tr("Minha atividade no FitCrat 💪"))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Abre direto no WhatsApp (ou WhatsApp Business). Devolve false se nenhum estiver instalado. */
    fun shareWhatsApp(context: Context, file: File): Boolean {
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                context.startActivity(sendIntent(context, file).setPackage(pkg))
                return true
            } catch (_: ActivityNotFoundException) {
            }
        }
        return false
    }

    /** Lista de apps do sistema (Instagram, Telegram, Drive...). */
    fun share(context: Context, file: File) {
        context.startActivity(Intent.createChooser(sendIntent(context, file), tr("Compartilhar vídeo")))
    }

    /** Compartilha a imagem do post (JPEG) pela lista de apps do sistema. Chamar fora da main thread para gravar. */
    suspend fun shareImage(context: Context, jpeg: ByteArray) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "images").apply { mkdirs() }
            dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
            File(dir, "fitcrat_${System.currentTimeMillis()}.jpg").apply { writeBytes(jpeg) }
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri(context, file))
            putExtra(Intent.EXTRA_TEXT, tr("Minha atividade no FitCrat 💪"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, tr("Compartilhar atividade")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Grava a imagem do post no cache (para compartilhar). */
    suspend fun imageFile(context: Context, jpeg: ByteArray): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        File(dir, "fitcrat_${System.currentTimeMillis()}.jpg").apply { writeBytes(jpeg) }
    }

    /** Envia o arquivo para um app (pkg) ou abre a lista do sistema (pkg nulo). Devolve false se o app não abriu. */
    fun shareFile(context: Context, file: File, mime: String, pkg: String?): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri(context, file))
            putExtra(Intent.EXTRA_TEXT, tr("Minha atividade no FitCrat 💪"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            if (pkg != null) context.startActivity(send.setPackage(pkg))
            else context.startActivity(Intent.createChooser(send, tr("Compartilhar")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    /** Copia para a galeria (vídeo em Filmes/FitCrat, imagem em Imagens/FitCrat). No Android 9 ou anterior precisa da permissão de armazenamento. */
    suspend fun saveToGallery(context: Context, file: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val name = file.name
            val image = name.endsWith(".jpg")
            val mime = if (image) "image/jpeg" else "video/mp4"
            val folder = if (image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_MOVIES
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/FitCrat")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val collection = if (image) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                val item = resolver.insert(collection, values)
                    ?: error(tr("a galeria recusou o arquivo"))
                try {
                    resolver.openOutputStream(item)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                        ?: error(tr("não foi possível gravar"))
                    values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(item, values, null, null)
                } catch (e: Throwable) {
                    resolver.delete(item, null, null)
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(folder), "FitCrat").apply { mkdirs() }
                val dest = File(dir, name)
                file.copyTo(dest, overwrite = true)
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mime), null)
            }
            Unit
        }
    }
}
