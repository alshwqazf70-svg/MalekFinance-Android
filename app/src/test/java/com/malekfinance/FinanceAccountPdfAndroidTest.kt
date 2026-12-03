package com.malekfinance

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Native Android PDF generation/rendering on JVM; no device/emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinanceAccountPdfAndroidTest {
    private val account = FinanceAccount(id=4, name="متجر المواد الغذائية والتوريدات", normalizedName="متجر", currencyCode="YER", accountType="BUSINESS")
    private fun event(i: Int, note: String = "شراء مواد غذائية") = FinanceAccountEvent("debt:$i", 1700000000000L+i, note, 500000, false, true, false)
    private fun inspect(events: List<FinanceAccountEvent>, name: String, expectedPages: IntRange) {
        val folder = File("build/outputs/account-export-review").apply { mkdirs() }
        val file = File(folder, "$name.pdf")
        val count = file.outputStream().use { FinanceAccountExportFiles.writePdf(it, account, events) }
        assertTrue("Expected compact pagination but got $count pages", count in expectedPages)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                assertEquals(count, renderer.pageCount)
                for (i in 0 until renderer.pageCount) renderer.openPage(i).use { page ->
                    assertEquals(842, page.width); assertEquals(595, page.height)
                    if(i==0) {
                        val bitmap=Bitmap.createBitmap(1684,1190,Bitmap.Config.ARGB_8888)
                        page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        File(folder,"$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                        val preview=Bitmap.createScaledBitmap(bitmap,500,353,true)
                        File(folder,"$name.jpg").outputStream().use { preview.compress(Bitmap.CompressFormat.JPEG,50,it) }
                        preview.recycle(); bitmap.recycle()
                    }
                }
            }
        }
    }
    @Test fun eightNormalRecordsAndSummaryFitOneLandscapePage() = inspect((1..8).map { event(it) },"eight-operations",1..1)
    @Test fun twelveRecordsUseAtMostTwoPages() = inspect((1..12).map { event(it) },"twelve-operations",1..2)
    @Test fun manyRecordsPaginateWithLandscapeSize() = inspect((1..65).map { event(it) },"many-operations",5..12)
    @Test fun longArabicDescriptionContinuesWithoutHangingOrClippingToOnePage() = inspect(listOf(event(1,"تفاصيل مشتريات طويلة ".repeat(3000))),"long-description",3..100)
    @Test fun emptyReportStillProducesValidLandscapePage() = inspect(emptyList(),"empty-account",1..1)
}
