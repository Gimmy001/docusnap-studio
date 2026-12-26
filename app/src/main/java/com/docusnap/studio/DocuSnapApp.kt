package com.docusnap.studio

import android.app.Application
import com.docusnap.studio.utils.FileUtils
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class DocuSnapApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        // Auto-clean stale temporary draft files older than 24 hours so app storage never bloats
        FileUtils.cleanupOldDrafts(applicationContext)
    }
}
