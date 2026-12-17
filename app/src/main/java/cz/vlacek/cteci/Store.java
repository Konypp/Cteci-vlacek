package cz.vlacek.cteci;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.JavascriptInterface;

/**
 * Záloha pokroku mimo WebView. WebView si localStorage ukládá na disk se zpožděním,
 * takže když instalace aktualizace aplikaci ukončí, poslední změny se mohou ztratit.
 * Každý zápis do localStorage se proto hned (synchronně) zkopíruje sem
 * a při spuštění se z této zálohy localStorage obnoví.
 */
final class Store {
    private final SharedPreferences prefs;

    Store(Context c) {
        prefs = c.getSharedPreferences("pokrok", Context.MODE_PRIVATE);
    }

    @JavascriptInterface
    public String load() {
        return prefs.getString("localStorage", null);
    }

    @JavascriptInterface
    public void save(String json) {
        prefs.edit().putString("localStorage", json).commit();
    }

    /** Skript vložený na začátek stránky, ještě před skriptem hry. */
    static final String BOOT_JS = "<script>(function(){var A=window.VlacekStore;if(!A)return;"
            + "var L=window.localStorage;"
            + "function dump(){try{var o={};for(var i=0;i<L.length;i++){var k=L.key(i);o[k]=L.getItem(k)}A.save(JSON.stringify(o))}catch(e){}}"
            + "try{var b=A.load();if(b){var o=JSON.parse(b);for(var k in o)L.setItem(k,o[k])}else dump()}catch(e){}"
            + "var P=Storage.prototype,si=P.setItem,ri=P.removeItem,cl=P.clear;"
            + "P.setItem=function(k,v){si.call(this,k,v);if(this===L)dump()};"
            + "P.removeItem=function(k){ri.call(this,k);if(this===L)dump()};"
            + "P.clear=function(){cl.call(this);if(this===L)dump()};"
            + "})();</script>";
}
