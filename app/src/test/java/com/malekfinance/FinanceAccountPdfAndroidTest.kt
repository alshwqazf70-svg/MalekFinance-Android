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

/** Real production table layout/Android Canvas on JVM; not PDF JNI or phone evidence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinanceAccountPdfAndroidTest {
    private val account = FinanceAccount(id=4, name="متجر المواد الغذائية والتوريدات", normalizedName="متجر", currencyCode="YER", accountType="BUSINESS")
    private fun event(i: Int, note: String = "شراء مواد غذائية") = FinanceAccountEvent("debt:$i", 1700000000000L+i, note, 500000, false, true, false)
    private fun inspect(events: List<FinanceAccountEvent>, name: String, expectedPages: IntRange) {
        val folder = File("build/outputs/account-export-review").apply { mkdirs() }
        var bitmap: Bitmap?=null
        var started=0
        var finished=0
        val sink=object : FinanceLandscapeTable.PageSink {
            override fun start(number: Int): android.graphics.Canvas {
                started++
                bitmap=Bitmap.createBitmap(842,595,Bitmap.Config.ARGB_8888)
                return android.graphics.Canvas(bitmap!!)
            }
            override fun finish() {
                val pageName = "$name-page-${(finished + 1).toString().padStart(2, '0')}"
                File(folder,"$pageName.png").outputStream().use { bitmap!!.compress(Bitmap.CompressFormat.PNG,100,it) }
                val preview=Bitmap.createScaledBitmap(bitmap!!,500,353,true)
                File(folder,"$pageName.jpg").outputStream().use { preview.compress(Bitmap.CompressFormat.JPEG,75,it) }
                if (finished == 0) {
                    File(folder,"$name.png").outputStream().use { bitmap!!.compress(Bitmap.CompressFormat.PNG,100,it) }
                    File(folder,"$name.jpg").outputStream().use { preview.compress(Bitmap.CompressFormat.JPEG,75,it) }
                }
                preview.recycle()
                bitmap?.recycle(); bitmap=null; finished++
            }
        }
        val count=FinanceAccountExportFiles.renderPdf(account,events) { title,meta,cols,rows,summary,footer ->
            FinanceLandscapeTable.render(title,meta,cols,rows,summary,footer,sink)
        }
        assertEquals(started,finished)
        assertEquals(started,count)
        assertTrue("Expected compact pagination but got $count pages",count in expectedPages)
        File(folder, "$name-pagination.txt").writeText(
            "pages=$count\nstarted=$started\nfinished=$finished\npage_size=842x595\n"
        )
    }

    @Test fun eightNormalRecordsAndSummaryFitOneLandscapePage() = inspect((1..8).map { event(it) },"eight-operations",1..1)
    @Test fun twelveRecordsUseAtMostTwoPages() = inspect((1..12).map { event(it) },"twelve-operations",1..2)
    @Test fun manyRecordsPaginateWithLandscapeSize() = inspect((1..65).map { event(it) },"many-operations",5..12)
    @Test fun longArabicDescriptionContinuesWithoutHangingOrClippingToOnePage() = inspect(listOf(event(1,"تفاصيل مشتريات طويلة ".repeat(3000))),"long-description",3..100)
    @Test fun emptyReportStillProducesValidLandscapePage() = inspect(emptyList(),"empty-account",1..1)
}
