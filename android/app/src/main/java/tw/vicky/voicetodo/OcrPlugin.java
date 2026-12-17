package tw.vicky.voicetodo;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.util.Base64;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;

/** On-device (offline, free) text recognition for photos, using ML Kit's bundled Chinese model. */
@CapacitorPlugin(name = "Ocr")
public class OcrPlugin extends Plugin {

    private TextRecognizer recognizer;

    @PluginMethod
    public void recognize(PluginCall call) {
        String data = call.getString("image");
        if (data == null) { call.reject("沒有圖片"); return; }
        int comma = data.indexOf(',');
        if (data.startsWith("data:") && comma > 0) data = data.substring(comma + 1);
        Bitmap bmp;
        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) { call.reject("圖片讀不到"); return; }
        if (bmp == null) { call.reject("圖片讀不到"); return; }
        if (recognizer == null) recognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        final int w = bmp.getWidth(), h = bmp.getHeight();
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener(text -> {
                JSArray lines = new JSArray();
                for (Text.TextBlock b : text.getTextBlocks()) {
                    for (Text.Line l : b.getLines()) {
                        Rect r = l.getBoundingBox();
                        if (r == null) continue;
                        JSObject o = new JSObject();
                        o.put("text", l.getText());
                        o.put("x", r.left); o.put("y", r.top); o.put("w", r.width()); o.put("h", r.height());
                        lines.put(o);
                    }
                }
                JSObject ret = new JSObject();
                ret.put("width", w); ret.put("height", h);
                ret.put("text", text.getText());
                ret.put("lines", lines);
                call.resolve(ret);
            })
            .addOnFailureListener(e -> call.reject("文字辨識失敗：" + e.getMessage()));
    }

    @Override
    protected void handleOnDestroy() {
        if (recognizer != null) recognizer.close();
    }
}
