package com.docusnap.studio

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class DocuSnapApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize PDFBox font & resource loader once for all on-device PDF operations
        PDFBoxResourceLoader.init(applicationContext)
    }
}
