package com.example.truyenhay.ui.reader

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.truyenhay.R
import com.example.truyenhay.databinding.ActivityPdfReaderBinding
import com.example.truyenhay.databinding.ItemPdfPageBinding
import java.io.File

class PdfReaderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPdfReaderBinding
    private var pdfRenderer: PdfRenderer? = null
    private var fileDescriptor: ParcelFileDescriptor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPdfReaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val title = intent.getStringExtra("BOOK_TITLE") ?: "PDF Reader"
        val filePath = intent.getStringExtra("FILE_PATH")

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = title
        binding.toolbar.setNavigationOnClickListener { finish() }

        if (filePath != null) {
            setupPdfRenderer(filePath)
        } else {
            Toast.makeText(this, getString(R.string.msg_no_pdf_found), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupPdfRenderer(filePath: String) {
        try {
            val file = File(filePath)
            fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            fileDescriptor?.let {
                pdfRenderer = PdfRenderer(it)
                val pageCount = pdfRenderer?.pageCount ?: 0
                
                binding.rvPdfPages.layoutManager = LinearLayoutManager(this)
                binding.rvPdfPages.adapter = PdfPageAdapter(pdfRenderer!!, pageCount)
            }
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.msg_pdf_error, e.message), Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onDestroy() {
        pdfRenderer?.close()
        fileDescriptor?.close()
        super.onDestroy()
    }

    inner class PdfPageAdapter(private val renderer: PdfRenderer, private val count: Int) :
        RecyclerView.Adapter<PdfPageAdapter.PageViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
            val binding = ItemPdfPageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return PageViewHolder(binding)
        }

        override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
            holder.bind(position)
        }

        override fun getItemCount(): Int = count

        inner class PageViewHolder(private val binding: ItemPdfPageBinding) :
            RecyclerView.ViewHolder(binding.root) {

            fun bind(position: Int) {
                val page = renderer.openPage(position)
                // Basic implementation: render at a reasonable scale
                val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                binding.pdfPageImage.setImageBitmap(bitmap)
                page.close()
            }
        }
    }
}
