package com.smarttoolbox.app.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * 把接收文件夹里的文件借给别的应用看（打开图片、播放视频）。
 * 只读、只限 received 这一个目录，别的一概不给。
 * 自己写一个几十行就够，不用引第三方库。
 */
class FileShareProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.smarttoolbox.app.share"

        fun uriFor(ctx: Context, name: String): Uri =
            Uri.parse("content://" + AUTHORITY + "/received/" + Uri.encode(name))
    }

    private fun dir(ctx: Context): File {
        val base = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        return File(base, "received")
    }

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("没有上下文")
        val name = uri.lastPathSegment ?: throw FileNotFoundException("没有文件名")
        val f = File(dir(ctx), name)
        if (!f.exists() || !f.canonicalPath.startsWith(dir(ctx).canonicalPath)) {
            throw FileNotFoundException(name)
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/octet-stream"

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?
    ): Int = 0
}
