package tw.vicky.voicetodo;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lets the app use voices from any installed TTS engine (Google, Samsung...). */
@CapacitorPlugin(name = "VoiceTTS")
public class VoicePlugin extends Plugin {

    private final Map<String, TextToSpeech> engines = new HashMap<>();
    private final Map<String, Boolean> ready = new HashMap<>();
    private final Map<String, List<Runnable>> waiting = new HashMap<>();

    private void withEngine(String pkg, Runnable then, Runnable fail) {
        if (Boolean.TRUE.equals(ready.get(pkg))) { then.run(); return; }
        List<Runnable> q = waiting.get(pkg);
        if (q != null) { q.add(then); return; }
        q = new ArrayList<>();
        q.add(then);
        waiting.put(pkg, q);
        final TextToSpeech[] holder = new TextToSpeech[1];
        holder[0] = new TextToSpeech(getContext(), status -> {
            List<Runnable> list = waiting.remove(pkg);
            if (status == TextToSpeech.SUCCESS) {
                ready.put(pkg, true);
                if (list != null) for (Runnable r : list) r.run();
            } else {
                engines.remove(pkg);
                if (fail != null) fail.run();
            }
        }, pkg);
        engines.put(pkg, holder[0]);
    }

    @PluginMethod
    public void engines(PluginCall call) {
        TextToSpeech probe = engines.values().isEmpty() ? null : engines.values().iterator().next();
        TextToSpeech t = probe != null ? probe : new TextToSpeech(getContext(), s -> {});
        JSArray arr = new JSArray();
        for (TextToSpeech.EngineInfo e : t.getEngines()) {
            JSObject o = new JSObject();
            o.put("name", e.name);
            o.put("label", e.label);
            arr.put(o);
        }
        if (probe == null) t.shutdown();
        JSObject ret = new JSObject();
        ret.put("engines", arr);
        call.resolve(ret);
    }

    @PluginMethod
    public void voices(PluginCall call) {
        String pkg = call.getString("engine");
        withEngine(pkg, () -> {
            TextToSpeech t = engines.get(pkg);
            JSArray arr = new JSArray();
            try {
                if (t != null && t.getVoices() != null) {
                    for (Voice v : t.getVoices()) {
                        Locale l = v.getLocale();
                        String lang = l.getLanguage();
                        if (!(lang.equals("zh") || lang.equals("cmn") || lang.equals("yue"))) continue;
                        if (v.getFeatures() != null && v.getFeatures().contains("notInstalled")) continue;
                        JSObject o = new JSObject();
                        o.put("name", v.getName());
                        o.put("lang", l.toLanguageTag());
                        o.put("country", l.getCountry());
                        o.put("network", v.isNetworkConnectionRequired());
                        arr.put(o);
                    }
                }
            } catch (Exception ignored) {}
            JSObject ret = new JSObject();
            ret.put("voices", arr);
            call.resolve(ret);
        }, () -> call.reject("engine failed"));
    }

    @PluginMethod
    public void speak(PluginCall call) {
        String pkg = call.getString("engine");
        String name = call.getString("voice");
        String text = call.getString("text", "");
        float rate = call.getFloat("rate", 1f);
        float pitch = call.getFloat("pitch", 1f);
        withEngine(pkg, () -> {
            TextToSpeech t = engines.get(pkg);
            if (t == null) { call.reject("no engine"); return; }
            try {
                if (name != null && t.getVoices() != null) {
                    for (Voice v : t.getVoices()) if (v.getName().equals(name)) { t.setVoice(v); break; }
                } else {
                    t.setLanguage(Locale.TRADITIONAL_CHINESE);
                }
                t.setSpeechRate(rate);
                t.setPitch(pitch);
                final String id = "u" + System.nanoTime();
                t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String s) {}
                    @Override public void onDone(String s) { if (id.equals(s)) call.resolve(); }
                    @Override public void onError(String s) { if (id.equals(s)) call.reject("tts error"); }
                });
                Bundle b = new Bundle();
                t.speak(text, TextToSpeech.QUEUE_FLUSH, b, id);
            } catch (Exception e) {
                call.reject(e.getMessage());
            }
        }, () -> call.reject("engine failed"));
    }

    @PluginMethod
    public void stop(PluginCall call) {
        for (TextToSpeech t : engines.values()) try { t.stop(); } catch (Exception ignored) {}
        call.resolve();
    }

    private boolean tryStart(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    @PluginMethod
    public void openInstall(PluginCall call) {
        String pkg = call.getString("engine", "com.google.android.tts");
        Intent a = new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA);
        a.setPackage(pkg);
        boolean ok = tryStart(a)
            || tryStart(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
            || tryStart(new Intent("com.android.settings.TTS_SETTINGS"))
            || tryStart(new Intent(Settings.ACTION_SETTINGS));
        JSObject ret = new JSObject();
        ret.put("opened", ok);
        call.resolve(ret);
    }

    @PluginMethod
    public void openSettings(PluginCall call) {
        boolean ok = tryStart(new Intent("com.android.settings.TTS_SETTINGS")) || tryStart(new Intent(Settings.ACTION_SETTINGS));
        JSObject ret = new JSObject();
        ret.put("opened", ok);
        call.resolve(ret);
    }

    @Override
    protected void handleOnDestroy() {
        for (TextToSpeech t : engines.values()) try { t.shutdown(); } catch (Exception ignored) {}
        engines.clear();
        ready.clear();
    }
}
