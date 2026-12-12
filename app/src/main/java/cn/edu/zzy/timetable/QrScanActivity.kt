package cn.edu.zzy.timetable

import android.view.View
import android.widget.TextView
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView

/**
 * 竖屏扫码页：中上方一个固定大小的取景方块。
 *
 * 复用 zxing-android-embedded 的 [CaptureActivity]（相机、权限、解码、结果回传
 * 都由库处理），只替换布局，并隐藏库自带的取景框和状态文字。
 */
class QrScanActivity : CaptureActivity() {

    override fun initializeContent(): DecoratedBarcodeView {
        setContentView(R.layout.activity_qr_scan)
        val scanner = findViewById<DecoratedBarcodeView>(R.id.zxing_barcode_scanner)
        scanner.viewFinder?.visibility = View.GONE
        scanner.statusView?.visibility = View.GONE

        val torch = findViewById<TextView>(R.id.qr_scan_torch)
        var torchOn = false
        torch.setOnClickListener {
            torchOn = !torchOn
            if (torchOn) scanner.setTorchOn() else scanner.setTorchOff()
            torch.text = if (torchOn) "关闭手电筒" else "打开手电筒"
        }

        findViewById<View>(R.id.qr_scan_cancel).setOnClickListener { finish() }
        return scanner
    }
}