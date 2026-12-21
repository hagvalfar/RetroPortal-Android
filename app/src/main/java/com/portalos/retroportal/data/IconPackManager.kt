package com.portalos.retroportal.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPackInfo(
    val packageName: String,
    val label: String,
)

/**
 * Supports standard Android launcher icon packs (Nova, Lawnchair, ADW, GO, Apex).
 * Reads appfilter.xml from res/xml or assets and maps app components/packages
 * to custom drawables inside the selected icon pack.
 */
object IconPackManager {
    private val THEME_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
    )

    fun discoverIconPacks(context: Context): List<IconPackInfo> {
        val pm = context.packageManager
        val found = linkedMapOf<String, IconPackInfo>()
        for (action in THEME_ACTIONS) {
            val intent = Intent(action)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            for (ri in resolved) {
                val pkg = ri.activityInfo.packageName
                if (pkg == context.packageName) continue
                found.putIfAbsent(pkg, IconPackInfo(pkg, ri.loadLabel(pm).toString()))
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    class LoadedPack(
        val packageName: String,
        private val res: Resources,
        private val byComponent: Map<String, String>,
        private val byPackage: Map<String, String>,
    ) {
        fun loadIconFor(componentName: String, pkg: String, sizePx: Int = 96): Bitmap? {
            val drawableName = byComponent[componentName] ?: byPackage[pkg] ?: return null
            val resId = res.getIdentifier(drawableName, "drawable", packageName)
            if (resId == 0) return null
            return runCatching {
                val d = res.getDrawable(resId, null)
                drawableToBitmap(d, sizePx)
            }.getOrNull()
        }
    }

    fun loadPack(context: Context, packageName: String): LoadedPack? = runCatching {
        val pm = context.packageManager
        val res = pm.getResourcesForApplication(packageName)
        val byComponent = mutableMapOf<String, String>()
        val byPackage = mutableMapOf<String, String>()

        val xmlId = res.getIdentifier("appfilter", "xml", packageName)
        val parsed = if (xmlId != 0) {
            res.getXml(xmlId).use { parseAppFilter(it, byComponent, byPackage) }
            true
        } else false

        if (!parsed) {
            runCatching {
                res.assets.open("appfilter.xml").use { stream ->
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    parseAppFilter(parser, byComponent, byPackage)
                }
            }
        }
        LoadedPack(packageName, res, byComponent, byPackage)
    }.getOrNull()

    private fun parseAppFilter(
        parser: XmlPullParser,
        byComponent: MutableMap<String, String>,
        byPackage: MutableMap<String, String>,
    ) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val comp = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!comp.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    // ComponentInfo{com.example/com.example.MainActivity}
                    val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                    byComponent[inner] = drawable
                    val slash = inner.indexOf('/')
                    if (slash > 0) {
                        val pkg = inner.substring(0, slash)
                        byPackage.putIfAbsent(pkg, drawable)
                    }
                }
            }
            event = parser.next()
        }
    }

    fun drawableToBitmap(drawable: Drawable, sizePx: Int = 96): Bitmap? = runCatching {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return@runCatching Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bmp
    }.getOrNull()
}
