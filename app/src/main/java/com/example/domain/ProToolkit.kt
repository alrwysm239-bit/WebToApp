package com.example.domain

import com.example.data.model.ProjectAsset
import java.util.Locale

data class WebPluginDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
)

data class UiComponentSnippet(
    val id: String,
    val categoryAr: String,
    val categoryEn: String,
    val titleAr: String,
    val titleEn: String,
    val htmlCss: String,
)

data class SvgIconAsset(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val svg: String,
)

data class ProjectStats(
    val totalProjects: Int,
    val activeFilesCount: Int,
    val htmlBytes: Int,
    val cssBytes: Int,
    val jsBytes: Int,
    val mediaBytes: Int,
    val pdfBytes: Int,
    val totalBytes: Int,
)

object ProToolkit {

    private const val PLUGIN_START = "<!-- WF_PLUGIN_BLOCK_START -->"
    private const val PLUGIN_END = "<!-- WF_PLUGIN_BLOCK_END -->"

    val availablePlugins: List<WebPluginDef> = listOf(
        WebPluginDef(
            id = "smooth_scroll",
            nameAr = "تمرير سلس (Smooth Scroll)",
            nameEn = "Smooth Scroll Navigation",
            descAr = "يجعل الانتقال بين روابط الأقسام ناعماً في جميع المتصفحات",
            descEn = "Smooth anchor scrolling across sections and links",
        ),
        WebPluginDef(
            id = "back_to_top",
            nameAr = "زر العودة للأعلى العائم",
            nameEn = "Floating Back-to-Top Button",
            descAr = "زر أنيق يظهر تلقائياً عند التمرير للأسفل للعودة لبداية الصفحة",
            descEn = "Auto-appearing floating button to scroll smoothly to top",
        ),
        WebPluginDef(
            id = "theme_toggle",
            nameAr = "مبدّل الوضع الليلي / النهاري",
            nameEn = "Dark / Light Theme Toggle",
            descAr = "زر حفظ وتبديل ألوان الصفحة عبر localStorage",
            descEn = "Persistent dark/light mode toggle saved in localStorage",
        ),
        WebPluginDef(
            id = "reading_progress",
            nameAr = "شريط تقدم القراءة العلوي",
            nameEn = "Top Reading Progress Bar",
            descAr = "شريط ملون أعلى الشاشة يوضح نسبة التمرير الحالية",
            descEn = "Gradient progress bar at the top showing scroll depth",
        ),
        WebPluginDef(
            id = "copy_code",
            nameAr = "زر نسخ تلقائي للأكواد (Copy Code)",
            nameEn = "Auto Copy-Code Buttons",
            descAr = "يضيف زر نسخ لكل كتلة <pre> أو <code> داخل صفحاتك",
            descEn = "Automatically attaches copy buttons to <pre> blocks",
        ),
        WebPluginDef(
            id = "toast_notify",
            nameAr = "إشعارات Toast تفاعلية",
            nameEn = "Interactive Toast Notifications",
            descAr = "دالة showToast(msg) أنيقة جاهزة لجميع الأزرار والنماذج",
            descEn = "Built-in showToast(msg) helper for buttons & forms",
        ),
        WebPluginDef(
            id = "lazy_images",
            nameAr = "تحميل كسول للصور (Lazy Load)",
            nameEn = "Auto Image Lazy Loading",
            descAr = "يسرّع تحميل الصفحات الطويلة بتفعيل loading='lazy' للصور",
            descEn = "Adds loading='lazy' to images to boost page speed",
        ),
    )

    fun applyPluginsToHtml(
        html: String,
        enabledIds: Set<String>,
        isRtl: Boolean,
    ): String {
        val cleaned = html.replace(
            Regex("""$PLUGIN_START[\s\S]*?$PLUGIN_END\s*""", RegexOption.IGNORE_CASE),
            "",
        )
        if (enabledIds.isEmpty()) return cleaned

        val cssParts = mutableListOf<String>()
        val jsParts = mutableListOf<String>()
        val htmlParts = mutableListOf<String>()

        if ("smooth_scroll" in enabledIds) {
            cssParts += "html { scroll-behavior: smooth; }"
        }
        if ("reading_progress" in enabledIds) {
            htmlParts += "<div id=\"wf-progress-bar\" aria-hidden=\"true\"></div>"
            cssParts += "#wf-progress-bar{position:fixed;top:0;left:0;height:3px;width:0%;z-index:99999;background:linear-gradient(90deg,#5B3DF5,#00C6FF);transition:width 80ms linear;}"
            jsParts += """
                window.addEventListener('scroll',function(){
                  var d=document.documentElement,b=document.getElementById('wf-progress-bar');
                  if(!b)return;
                  var max=d.scrollHeight-d.clientHeight;
                  b.style.width=(max>0?(d.scrollTop/max)*100:0)+'%';
                },{passive:true});
            """.trimIndent()
        }
        if ("back_to_top" in enabledIds) {
            val side = if (isRtl) "left:18px" else "right:18px"
            htmlParts += "<button id=\"wf-top-btn\" type=\"button\" title=\"Top\">↑</button>"
            cssParts += "#wf-top-btn{position:fixed;bottom:20px;$side;z-index:99998;width:44px;height:44px;border:none;border-radius:999px;background:#5B3DF5;color:#fff;font-size:18px;font-weight:700;cursor:pointer;box-shadow:0 8px 20px rgba(91,61,245,.4);opacity:0;pointer-events:none;transition:opacity .25s,transform .25s;}#wf-top-btn.show{opacity:1;pointer-events:auto;}"
            jsParts += """
                (function(){
                  var btn=document.getElementById('wf-top-btn');if(!btn)return;
                  window.addEventListener('scroll',function(){btn.classList.toggle('show',window.scrollY>220);},{passive:true});
                  btn.addEventListener('click',function(){window.scrollTo({top:0,behavior:'smooth'});});
                })();
            """.trimIndent()
        }
        if ("theme_toggle" in enabledIds) {
            val side = if (isRtl) "left:18px" else "right:18px"
            val label = if (isRtl) "🌓 المظهر" else "🌓 Theme"
            htmlParts += "<button id=\"wf-theme-btn\" type=\"button\">$label</button>"
            cssParts += "#wf-theme-btn{position:fixed;bottom:74px;$side;z-index:99997;padding:8px 12px;border-radius:999px;border:1px solid rgba(148,163,184,.4);background:rgba(15,23,42,.88);color:#fff;font-size:12px;cursor:pointer;backdrop-filter:blur(8px);}body.wf-light{background:#f8fafc!important;color:#0f172a!important;}"
            jsParts += """
                (function(){
                  var b=document.getElementById('wf-theme-btn');if(!b)return;
                  if(localStorage.getItem('wf_theme')==='light'){document.body.classList.add('wf-light');}
                  b.addEventListener('click',function(){
                    var light=document.body.classList.toggle('wf-light');
                    localStorage.setItem('wf_theme',light?'light':'dark');
                  });
                })();
            """.trimIndent()
        }
        if ("copy_code" in enabledIds) {
            val copyTxt = if (isRtl) "نسخ" else "Copy"
            val copiedTxt = if (isRtl) "تم ✓" else "Copied ✓"
            cssParts += "pre{position:relative;}.wf-copy-btn{position:absolute;top:8px;right:8px;padding:4px 9px;border-radius:8px;border:1px solid rgba(255,255,255,.2);background:rgba(91,61,245,.85);color:#fff;font-size:11px;cursor:pointer;}"
            jsParts += """
                document.querySelectorAll('pre').forEach(function(p){
                  if(p.querySelector('.wf-copy-btn'))return;
                  var b=document.createElement('button');b.className='wf-copy-btn';b.type='button';b.textContent='$copyTxt';
                  b.onclick=function(){navigator.clipboard&&navigator.clipboard.writeText(p.innerText);b.textContent='$copiedTxt';setTimeout(function(){b.textContent='$copyTxt';},1500);};
                  p.appendChild(b);
                });
            """.trimIndent()
        }
        if ("toast_notify" in enabledIds) {
            htmlParts += "<div id=\"wf-toast-container\" aria-live=\"polite\"></div>"
            cssParts += "#wf-toast-container{position:fixed;bottom:24px;left:50%;transform:translateX(-50%);z-index:100000;display:flex;flex-direction:column;gap:8px;align-items:center;pointer-events:none;}.wf-toast-item{background:rgba(15,23,42,.95);color:#F8FAFC;border:1px solid rgba(91,61,245,.55);padding:10px 18px;border-radius:999px;font-size:13px;font-weight:600;box-shadow:0 10px 26px rgba(0,0,0,.38);opacity:0;transform:translateY(8px);transition:opacity .22s ease,transform .22s ease;}.wf-toast-item.visible{opacity:1;transform:translateY(0);}"
            jsParts += """
                window.showToast=function(msg,duration){
                  var c=document.getElementById('wf-toast-container');if(!c)return;
                  var t=document.createElement('div');t.className='wf-toast-item';t.textContent=String(msg||'');
                  c.appendChild(t);
                  requestAnimationFrame(function(){t.classList.add('visible');});
                  setTimeout(function(){t.classList.remove('visible');setTimeout(function(){t.remove();},240);},duration||2600);
                };
            """.trimIndent()
        }

        var workingHtml = cleaned
        if ("lazy_images" in enabledIds) {
            workingHtml = Regex("""<img\b(?![^>]*\bloading\s*=)([^>]*)>""", RegexOption.IGNORE_CASE)
                .replace(workingHtml) { m -> "<img loading=\"lazy\"${m.groupValues[1]}>" }
            jsParts += """
                document.querySelectorAll('img:not([loading])').forEach(function(img){img.setAttribute('loading','lazy');});
            """.trimIndent()
        }
        if ("toast_notify" in enabledIds) {
            htmlParts += "<div id=\"wf-toast-container\" aria-live=\"polite\"></div>"
            cssParts += "#wf-toast-container{position:fixed;bottom:24px;left:50%;transform:translateX(-50%);z-index:100000;display:flex;flex-direction:column;gap:8px;align-items:center;pointer-events:none;}.wf-toast-item{background:rgba(15,23,42,.95);color:#F8FAFC;border:1px solid rgba(91,61,245,.55);padding:10px 18px;border-radius:999px;font-size:13px;font-weight:600;box-shadow:0 10px 26px rgba(0,0,0,.38);opacity:0;transform:translateY(8px);transition:opacity .22s ease,transform .22s ease;}.wf-toast-item.visible{opacity:1;transform:translateY(0);}"
            jsParts += """
                window.showToast=function(msg,duration){
                  var c=document.getElementById('wf-toast-container');if(!c)return;
                  var t=document.createElement('div');t.className='wf-toast-item';t.textContent=String(msg||'');
                  c.appendChild(t);
                  requestAnimationFrame(function(){t.classList.add('visible');});
                  setTimeout(function(){t.classList.remove('visible');setTimeout(function(){t.remove();},240);},duration||2600);
                };
            """.trimIndent()
        }

        var workingHtml = cleaned
        if ("lazy_images" in enabledIds) {
            workingHtml = Regex("""<img\b(?![^>]*\bloading\s*=)([^>]*)>""", RegexOption.IGNORE_CASE)
                .replace(workingHtml) { m -> "<img loading=\"lazy\"${m.groupValues[1]}>" }
            jsParts += """
                document.querySelectorAll('img:not([loading])').forEach(function(img){img.setAttribute('loading','lazy');});
            """.trimIndent()
        }

        val block = buildString {
            appendLine(PLUGIN_START)
            if (cssParts.isNotEmpty()) {
                appendLine("<style>")
                cssParts.forEach { appendLine(it) }
                appendLine("</style>")
            }
            htmlParts.forEach { appendLine(it) }
            if (jsParts.isNotEmpty()) {
                appendLine("<script>")
                jsParts.forEach { appendLine(it) }
                appendLine("</script>")
            }
            appendLine(PLUGIN_END)
        }

        return if (workingHtml.contains("</body>", ignoreCase = true)) {
            workingHtml.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$block</body>")
        } else {
            "$workingHtml\n$block"
        }
    }

    fun generateCustomCssBlock(
        paddingPx: Int,
        marginPx: Int,
        borderRadiusPx: Int,
        shadowBlurPx: Int,
        bgStartHex: String,
        bgEndHex: String,
        gradientAngle: Int,
        flexDirection: String,
        justifyContent: String,
        textColorHex: String = "#F8FAFC",
    ): String {
        val shadow = if (shadowBlurPx > 0) "0 ${(shadowBlurPx / 3).coerceAtLeast(2)}px ${shadowBlurPx}px rgba(0, 0, 0, 0.35)" else "none"
        return """
            .wf-styled-box {
              display: flex;
              flex-direction: $flexDirection;
              justify-content: $justifyContent;
              align-items: center;
              gap: 12px;
              padding: ${paddingPx}px;
              margin: ${marginPx}px auto;
              border-radius: ${borderRadiusPx}px;
              background: linear-gradient(${gradientAngle}deg, $bgStartHex, $bgEndHex);
              color: $textColorHex;
              box-shadow: $shadow;
              box-sizing: border-box;
            }
        """.trimIndent()
    }

    fun injectCssIntoProjectHtml(html: String, cssRule: String): String {
        val styleBlock = "\n<style>\n$cssRule\n</style>\n"
        return when {
            html.contains("</head>", ignoreCase = true) ->
                html.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$styleBlock</head>")
            html.contains("<body", ignoreCase = true) ->
                "$styleBlock$html"
            else -> "$html$styleBlock"
        }
    }

    fun insertHtmlSnippetBeforeBodyEnd(html: String, snippet: String): String {
        return if (html.contains("</body>", ignoreCase = true)) {
            html.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "\n$snippet\n</body>")
        } else {
            "$html\n$snippet"
        }
    }

    fun generateFontFaceCss(assets: List<ProjectAsset>): String {
        val fonts = assets.filter { asset ->
            val p = asset.path.lowercase(Locale.US)
            p.endsWith(".ttf") || p.endsWith(".otf") || p.endsWith(".woff") || p.endsWith(".woff2")
        }
        if (fonts.isEmpty()) return ""
        return buildString {
            fonts.forEach { asset ->
                val family = asset.path.substringAfterLast('/').substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "")
                    .ifBlank { "CustomFont" }
                val format = when {
                    asset.path.endsWith(".woff2", true) -> "woff2"
                    asset.path.endsWith(".woff", true) -> "woff"
                    asset.path.endsWith(".otf", true) -> "opentype"
                    else -> "truetype"
                }
                appendLine("@font-face {")
                appendLine("  font-family: '$family';")
                appendLine("  src: url('./${asset.path.trimStart('/')}') format('$format');")
                appendLine("  font-display: swap;")
                appendLine("}")
            }
            val firstFamily = fonts.first().path.substringAfterLast('/').substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "")
                .ifBlank { "CustomFont" }
            appendLine("body { font-family: '$firstFamily', system-ui, sans-serif; }")
        }
    }

    fun computeProjectStats(
        totalProjectsCount: Int,
        htmlContent: String,
        assets: List<ProjectAsset>,
    ): ProjectStats {
        var htmlBytes = htmlContent.toByteArray(Charsets.UTF_8).size
        var cssBytes = 0
        var jsBytes = 0
        var mediaBytes = 0
        var pdfBytes = 0
        assets.forEach { asset ->
            val size = asset.sizeBytes.takeIf { it > 0 }
                ?: asset.textContent?.toByteArray(Charsets.UTF_8)?.size
                ?: ((asset.base64Content?.length ?: 0) * 3 / 4)
            val p = asset.path.lowercase(Locale.US)
            when {
                p.endsWith(".html") || p.endsWith(".htm") -> htmlBytes += size
                p.endsWith(".css") -> cssBytes += size
                p.endsWith(".js") || p.endsWith(".mjs") -> jsBytes += size
                p.endsWith(".pdf") || asset.mimeType.equals("application/pdf", true) -> pdfBytes += size
                else -> mediaBytes += size
            }
        }
        return ProjectStats(
            totalProjects = totalProjectsCount,
            activeFilesCount = assets.size + 1,
            htmlBytes = htmlBytes,
            cssBytes = cssBytes,
            jsBytes = jsBytes,
            mediaBytes = mediaBytes,
            pdfBytes = pdfBytes,
            totalBytes = htmlBytes + cssBytes + jsBytes + mediaBytes + pdfBytes,
        )
    }

    val componentSnippets: List<UiComponentSnippet> = listOf(
        UiComponentSnippet(
            id = "navbar",
            categoryAr = "التنقل",
            categoryEn = "Navigation",
            titleAr = "شريط تنقل عصري (Glass Navbar)",
            titleEn = "Modern Glass Navbar",
            htmlCss = """
<nav style="display:flex;justify-content:space-between;align-items:center;padding:14px 20px;background:rgba(15,23,42,.85);backdrop-filter:blur(10px);border-radius:16px;border:1px solid rgba(255,255,255,.12);margin-bottom:16px;">
  <strong style="font-size:18px;color:#00C6FF;">WebBrand</strong>
  <div style="display:flex;gap:14px;font-size:14px;">
    <a href="#features" style="color:#E2E8F0;text-decoration:none;">المميزات</a>
    <a href="#pricing" style="color:#E2E8F0;text-decoration:none;">الأسعار</a>
    <a href="#contact" style="color:#34E0A1;text-decoration:none;font-weight:700;">تواصل</a>
  </div>
</nav>
            """.trimIndent(),
        ),
        UiComponentSnippet(
            id = "hero",
            categoryAr = "الرئيسية",
            categoryEn = "Hero",
            titleAr = "قسم واجهة رئيسية جذاب (Hero Section)",
            titleEn = "Gradient Hero Banner",
            htmlCss = """
<section style="text-align:center;padding:42px 20px;border-radius:22px;background:linear-gradient(135deg,#5B3DF5,#00C6FF);color:#fff;margin-bottom:20px;">
  <h1 style="margin:0 0 10px;font-size:28px;">أطلق مشروعك الرقمي باحترافية</h1>
  <p style="margin:0 0 18px;opacity:.92;font-size:15px;">تصميم متجاوب سريع الأداء يدعم الهواتف والمتصفحات الحديثة</p>
  <a href="#start" style="display:inline-block;padding:12px 26px;border-radius:999px;background:#0C0A20;color:#fff;text-decoration:none;font-weight:700;">ابدأ الآن</a>
</section>
            """.trimIndent(),
        ),
        UiComponentSnippet(
            id = "cards_grid",
            categoryAr = "بطاقات",
            categoryEn = "Cards",
            titleAr = "شبكة بطاقات ميزات متجاوبة",
            titleEn = "Responsive Feature Cards Grid",
            htmlCss = """
<section id="features" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:14px;margin:18px 0;">
  <article style="padding:18px;border-radius:16px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.12);">
    <h3 style="margin:0 0 6px;color:#00C6FF;">أداء فائق</h3>
    <p style="margin:0;opacity:.85;font-size:14px;">تحميل فوري وتجربة استخدام سلسة على كافة الشاشات.</p>
  </article>
  <article style="padding:18px;border-radius:16px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.12);">
    <h3 style="margin:0 0 6px;color:#34E0A1;">أمان عالي</h3>
    <p style="margin:0;opacity:.85;font-size:14px;">حماية بيانات المستخدمين وتوافق كامل مع المعايير الحديثة.</p>
  </article>
</section>
            """.trimIndent(),
        ),
        UiComponentSnippet(
            id = "pricing",
            categoryAr = "تسعير",
            categoryEn = "Pricing",
            titleAr = "بطاقة خطة أسعار احترافية (Pro Plan)",
            titleEn = "Pro Pricing Card",
            htmlCss = """
<section id="pricing" style="max-width:340px;margin:20px auto;padding:22px;border-radius:20px;background:#161433;border:2px solid #5B3DF5;text-align:center;color:#fff;">
  <span style="padding:4px 12px;border-radius:999px;background:rgba(91,61,245,.25);color:#A5B4FC;font-size:12px;">الأكثر طلباً</span>
  <h2 style="margin:12px 0 4px;">الباقة الاحترافية</h2>
  <div style="font-size:32px;font-weight:800;color:#34E0A1;">$19<span style="font-size:14px;opacity:.7;">/شهرياً</span></div>
  <ul style="list-style:none;padding:0;margin:14px 0;font-size:14px;opacity:.9;line-height:1.9;">
    <li>✓ مشاريع غير محدودة</li>
    <li>✓ دعم فني سريع</li>
    <li>✓ تصدير كامل للملفات</li>
  </ul>
  <button type="button" style="width:100%;padding:12px;border:none;border-radius:12px;background:#5B3DF5;color:#fff;font-weight:700;cursor:pointer;">اشترك الآن</button>
</section>
            """.trimIndent(),
        ),
        UiComponentSnippet(
            id = "contact_form",
            categoryAr = "نماذج",
            categoryEn = "Forms",
            titleAr = "نموذج تواصل أنيق",
            titleEn = "Clean Contact Form",
            htmlCss = """
<form id="contact" onsubmit="event.preventDefault();alert('تم استلام رسالتك بنجاح!');" style="max-width:460px;margin:20px auto;padding:20px;border-radius:18px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.12);display:flex;flex-direction:column;gap:10px;">
  <h3 style="margin:0 0 4px;">تواصل معنا</h3>
  <input type="text" required placeholder="الاسم الكامل" style="padding:11px;border-radius:10px;border:1px solid rgba(255,255,255,.18);background:#0C0A20;color:#fff;" />
  <input type="email" required placeholder="البريد الإلكتروني" style="padding:11px;border-radius:10px;border:1px solid rgba(255,255,255,.18);background:#0C0A20;color:#fff;" />
  <textarea rows="3" required placeholder="رسالتك..." style="padding:11px;border-radius:10px;border:1px solid rgba(255,255,255,.18);background:#0C0A20;color:#fff;"></textarea>
  <button type="submit" style="padding:12px;border:none;border-radius:12px;background:linear-gradient(90deg,#5B3DF5,#00C6FF);color:#fff;font-weight:700;cursor:pointer;">إرسال الرسالة</button>
</form>
            """.trimIndent(),
        ),
        UiComponentSnippet(
            id = "footer",
            categoryAr = "تذييل",
            categoryEn = "Footer",
            titleAr = "تذييل موقع متكامل (Footer)",
            titleEn = "Responsive Footer",
            htmlCss = """
<footer style="margin-top:28px;padding:20px;border-top:1px solid rgba(255,255,255,.12);text-align:center;font-size:13px;opacity:.8;">
  <p style="margin:0 0 6px;">© 2026 جميع الحقوق محفوظة</p>
  <div style="display:flex;justify-content:center;gap:16px;">
    <a href="#" style="color:#00C6FF;text-decoration:none;">الخصوصية</a>
    <a href="#" style="color:#00C6FF;text-decoration:none;">الشروط</a>
  </div>
</footer>
            """.trimIndent(),
        ),
    )

    val svgIcons: List<SvgIconAsset> = listOf(
        SvgIconAsset("home", "الرئيسية", "Home", """<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 10.5 12 3l9 7.5V21h-6v-6H9v6H3Z"/></svg>"""),
        SvgIconAsset("rocket", "صاروخ", "Rocket", """<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4.5 16.5c-1.5 1.26-2 5-2 5s3.74-.5 5-2c.71-.84.7-2.13-.09-2.91a2.18 2.18 0 0 0-2.91-.09Z"/><path d="M12 15l-3-3a22 22 0 0 1 2-3.95A12.88 12.88 0 0 1 22 2c0 2.72-.78 7.5-6 11a22.35 22.35 0 0 1-4 2Z"/></svg>"""),
        SvgIconAsset("star", "نجمة", "Star", """<svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor"><path d="m12 2 3.09 6.26L22 9.27l-5 4.87L18.18 21 12 17.77 5.82 21 7 14.14 2 9.27l6.91-1.01L12 2Z"/></svg>"""),
        SvgIconAsset("shield", "حماية", "Shield", """<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z"/></svg>"""),
        SvgIconAsset("cart", "سلة تسوق", "Cart", """<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M2 3h3l2.6 12h11.4l2-8H6.2"/></svg>"""),
        SvgIconAsset("bolt", "سرعة", "Bolt", """<svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor"><path d="M13 2 3 14h8l-1 8 10-12h-8l1-8Z"/></svg>"""),
        SvgIconAsset("mail", "بريد", "Mail", """<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></svg>"""),
        SvgIconAsset("check", "صح", "Check", """<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M20 6 9 17l-5-5"/></svg>"""),
    )
}
