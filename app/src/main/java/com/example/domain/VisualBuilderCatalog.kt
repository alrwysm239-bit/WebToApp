package com.example.domain

import com.example.data.model.ProjectType

enum class BuilderBlockKind(val labelAr: String, val labelEn: String) {
    NAVBAR("شريط تنقل علوي", "Top Navbar"),
    HERO("واجهة رئيسية (Hero)", "Hero Section"),
    STATS("بطاقات إحصائيات", "Stats KPI Row"),
    FEATURES("شبكة ميزات", "Features Grid"),
    CRUD_LIST("قائمة بيانات + إضافة/حذف", "CRUD Table & Form"),
    STORE_GRID("منتجات + سلة تسوق", "Products + Cart"),
    CHART_PANEL("رسم بياني تفاعلي", "Analytics Chart"),
    CONTACT_FORM("نموذج تواصل ذكي", "Contact Form"),
    MODAL_CTA("نافذة منبثقة تفاعلية", "Interactive Modal"),
    FOOTER("تذييل متجاوب", "Responsive Footer"),
}

data class VisualBlockItem(
    val uid: String,
    val kind: BuilderBlockKind,
    val title: String,
    val subtitle: String,
    val ctaText: String,
)

data class SpecializedBuilderPreset(
    val id: String,
    val number: Int,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val defaultType: ProjectType,
    val accentHex: String,
    val defaultBlocks: List<VisualBlockItem>,
    val buildHtml: (appTitle: String, accentHex: String, isRtl: Boolean) -> String,
)

object VisualBuilderCatalog {

    val specializedBuilders: List<SpecializedBuilderPreset> = listOf(
        SpecializedBuilderPreset(
            id = "uiux_landing",
            number = 1,
            titleAr = "منشئ واجهات المواقع UI/UX",
            titleEn = "UI/UX Landing Builder",
            descAr = "صفحة هبوط عصرية متجاوبة مع أقسام تفاعلية",
            descEn = "Modern responsive landing page & interactive hero",
            defaultType = ProjectType.WEBSITE,
            accentHex = "#5B3DF5",
            defaultBlocks = listOf(
                VisualBlockItem("b1", BuilderBlockKind.NAVBAR, "WebBrand", "الرئيسية • المميزات • التواصل", "ابدأ الآن"),
                VisualBlockItem("b2", BuilderBlockKind.HERO, "صمّم مستقبلك الرقمي", "تجربة مستخدم سريعة ومتجاوبة على كل الشاشات", "جرّب مجاناً"),
                VisualBlockItem("b3", BuilderBlockKind.FEATURES, "لماذا تختارنا؟", "سرعة فائقة، أمان، وتصميم عصري", "اكتشف"),
                VisualBlockItem("b4", BuilderBlockKind.FOOTER, "جميع الحقوق محفوظة 2026", "الخصوصية • الشروط", ""),
            ),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <nav class="wf-nav"><strong>${esc(title)}</strong><div class="links"><a href="#feat">${if (rtl) "المميزات" else "Features"}</a><a href="#cta">${if (rtl) "ابدأ" else "Start"}</a></div></nav>
                    <section class="wf-hero">
                      <span class="pill">UI/UX PRO</span>
                      <h1>${esc(title)}</h1>
                      <p>${if (rtl) "تجربة رقمية متجاوبة بتصميم زجاجي وتدرجات لونية حديثة." else "Sleek responsive web experience with modern glass aesthetics."}</p>
                      <a href="#feat" class="btn-primary">${if (rtl) "استكشف المميزات" else "Explore Features"}</a>
                    </section>
                    <section id="feat" class="grid3">
                      <div class="card"><h3>⚡ ${if (rtl) "أداء فوري" else "Fast"}</h3><p>${if (rtl) "تحميل سريع بدون تقطيع." else "Smooth rendering on all screens."}</p></div>
                      <div class="card"><h3>🎨 ${if (rtl) "تصميم مرن" else "Responsive"}</h3><p>${if (rtl) "متوافق مع الهاتف والتابلت." else "Mobile-first CSS Grid."}</p></div>
                      <div class="card"><h3>🔒 ${if (rtl) "جاهز للنشر" else "Production"}</h3><p>${if (rtl) "كود نظيف قابل للتعديل." else "Clean semantic HTML5."}</p></div>
                    </section>
                    <section id="cta" class="card center">
                      <h2>${if (rtl) "جاهز للانطلاق؟" else "Ready to launch?"}</h2>
                      <button class="btn-primary" onclick="alert('${if (rtl) "مرحباً بك في " else "Welcome to "}${escJs(title)}')">${if (rtl) "ابدأ المشروع الآن" else "Get Started"}</button>
                    </section>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "auth_portal",
            number = 2,
            titleAr = "بوابة تسجيل الدخول والحسابات",
            titleEn = "Login & Signup Auth App",
            descAr = "شاشات دخول وتسجيل وحفظ جلسة المستخدم محلياً",
            descEn = "Login, signup & persistent localStorage session",
            defaultType = ProjectType.APP,
            accentHex = "#00C6FF",
            defaultBlocks = listOf(
                VisualBlockItem("a1", BuilderBlockKind.HERO, "تسجيل الدخول", "إدارة الحساب والملف الشخصي", "دخول"),
            ),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="auth-box card">
                      <h2>🔐 ${esc(title)}</h2>
                      <div class="tabs">
                        <button class="tab active" onclick="setMode('login',this)">${if (rtl) "دخول" else "Sign In"}</button>
                        <button class="tab" onclick="setMode('signup',this)">${if (rtl) "حساب جديد" else "Sign Up"}</button>
                      </div>
                      <form id="authForm" onsubmit="handleAuth(event)" class="stack">
                        <input id="uName" type="text" placeholder="${if (rtl) "الاسم الكامل" else "Full Name"}" style="display:none"/>
                        <input id="uEmail" type="email" required placeholder="${if (rtl) "البريد الإلكتروني" else "Email Address"}"/>
                        <input id="uPass" type="password" required minlength="4" placeholder="${if (rtl) "كلمة المرور" else "Password"}"/>
                        <button class="btn-primary" type="submit">${if (rtl) "متابعة" else "Continue"}</button>
                      </form>
                      <div id="profileBox" style="display:none;text-align:center;">
                        <p id="welcomeMsg"></p>
                        <button class="btn-ghost" onclick="logout()">${if (rtl) "تسجيل الخروج" else "Sign Out"}</button>
                      </div>
                    </div>
                    <script>
                    var mode='login';
                    function setMode(m,el){mode=m;document.querySelectorAll('.tab').forEach(function(t){t.classList.remove('active');});el.classList.add('active');document.getElementById('uName').style.display=m==='signup'?'block':'none';}
                    function showUser(u){document.getElementById('authForm').style.display='none';document.getElementById('profileBox').style.display='block';document.getElementById('welcomeMsg').textContent='${if (rtl) "مرحباً " else "Welcome "}'+(u.name||u.email)+' ✓';}
                    function handleAuth(e){e.preventDefault();var u={name:document.getElementById('uName').value,email:document.getElementById('uEmail').value};localStorage.setItem('wf_user',JSON.stringify(u));showUser(u);}
                    function logout(){localStorage.removeItem('wf_user');location.reload();}
                    (function(){var s=localStorage.getItem('wf_user');if(s){try{showUser(JSON.parse(s));}catch(e){}}})();
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "local_db_crud",
            number = 3,
            titleAr = "تطبيق قاعدة بيانات وإدارة سجلات CRUD",
            titleEn = "Local Database CRUD Manager",
            descAr = "إضافة وبحث وتعديل وحذف السجلات مع حفظ دائم",
            descEn = "Create, search, edit & delete persistent records",
            defaultType = ProjectType.APP,
            accentHex = "#34E0A1",
            defaultBlocks = listOf(
                VisualBlockItem("d1", BuilderBlockKind.CRUD_LIST, "سجل البيانات الذكي", "إضافة وبحث وتعديل فوري", "إضافة سجل"),
            ),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="card">
                      <h2>🗄️ ${esc(title)}</h2>
                      <div class="row-gap">
                        <input id="recTitle" placeholder="${if (rtl) "عنوان السجل..." else "Record title..."}" style="flex:1"/>
                        <input id="recTag" placeholder="${if (rtl) "التصنيف" else "Tag"}" style="width:110px"/>
                        <button class="btn-primary" onclick="addRec()">+</button>
                      </div>
                      <input id="searchBox" oninput="render()" placeholder="🔍 ${if (rtl) "بحث فوري..." else "Search records..."}" style="margin-top:10px;width:100%"/>
                      <div id="recList" class="stack" style="margin-top:12px;"></div>
                    </div>
                    <script>
                    var KEY='wf_crud_v1';
                    function load(){try{return JSON.parse(localStorage.getItem(KEY)||'[]');}catch(e){return[];}}
                    function save(d){localStorage.setItem(KEY,JSON.stringify(d));}
                    function addRec(){var t=document.getElementById('recTitle').value.trim();if(!t)return;var tag=document.getElementById('recTag').value.trim()||'General';var d=load();d.unshift({id:Date.now(),title:t,tag:tag});save(d);document.getElementById('recTitle').value='';render();}
                    function delRec(id){save(load().filter(function(x){return x.id!==id;}));render();}
                    function render(){var q=(document.getElementById('searchBox').value||'').toLowerCase();var d=load().filter(function(x){return x.title.toLowerCase().indexOf(q)>=0||x.tag.toLowerCase().indexOf(q)>=0;});var box=document.getElementById('recList');box.innerHTML=d.length?d.map(function(r){return '<div class="item-row"><div><strong>'+r.title.replace(/</g,'&lt;')+'</strong><div class="muted">'+r.tag+'</div></div><button class="btn-danger" onclick="delRec('+r.id+')">✕</button></div>';}).join(''):'<p class="muted">${if (rtl) "لا توجد سجلات بعد — أضف أول سجل" else "No records yet"}</p>';}
                    render();
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "admin_dashboard",
            number = 4,
            titleAr = "لوحة تحكم إدارية + رسوم بيانية",
            titleEn = "Admin Dashboard & Charts",
            descAr = "مؤشرات KPI ومخطط بياني Canvas وجدول عمليات",
            descEn = "KPI cards, live Canvas bar chart & activity log",
            defaultType = ProjectType.APP,
            accentHex = "#7C5CFF",
            defaultBlocks = listOf(
                VisualBlockItem("c1", BuilderBlockKind.STATS, "لوحة الأداء", "ملخص المبيعات والزيارات", ""),
                VisualBlockItem("c2", BuilderBlockKind.CHART_PANEL, "النمو الأسبوعي", "مخطط تفاعلي", "تحديث"),
            ),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="stack">
                      <h2>📊 ${esc(title)}</h2>
                      <div class="grid3">
                        <div class="card kpi"><span class="muted">${if (rtl) "المستخدمون" else "Users"}</span><strong id="k1">1,482</strong></div>
                        <div class="card kpi"><span class="muted">${if (rtl) "الإيرادات" else "Revenue"}</span><strong id="k2">$9,340</strong></div>
                        <div class="card kpi"><span class="muted">${if (rtl) "النمو" else "Growth"}</span><strong style="color:#34E0A1;">+24%</strong></div>
                      </div>
                      <div class="card">
                        <div class="row-between"><strong>${if (rtl) "الأداء الشهري" else "Monthly Trend"}</strong><button class="btn-ghost" onclick="randomizeChart()">↻ ${if (rtl) "تحديث" else "Refresh"}</button></div>
                        <canvas id="dashChart" height="160" style="width:100%;margin-top:10px;"></canvas>
                      </div>
                    </div>
                    <script>
                    function drawChart(vals){var c=document.getElementById('dashChart');var ctx=c.getContext('2d');c.width=c.clientWidth||320;ctx.clearRect(0,0,c.width,c.height);var w=(c.width-20)/vals.length;vals.forEach(function(v,i){var h=(v/100)*(c.height-30);ctx.fillStyle='${accent}';ctx.fillRect(10+i*w+4,c.height-h-18,w-10,h);ctx.fillStyle='#A8AED8';ctx.font='11px sans-serif';ctx.fillText(v,10+i*w+8,c.height-4);});}
                    function randomizeChart(){drawChart(Array.from({length:7},function(){return Math.floor(25+Math.random()*70);}));}
                    randomizeChart();
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "ecommerce_store",
            number = 5,
            titleAr = "منشئ متجر إلكتروني + سلة تسوق",
            titleEn = "E-Commerce Store & Cart",
            descAr = "عرض منتجات وتصنيفات وسلة مشتريات بحساب تلقائي",
            descEn = "Product catalog, cart drawer & instant checkout total",
            defaultType = ProjectType.APP,
            accentHex = "#06B6D4",
            defaultBlocks = listOf(
                VisualBlockItem("e1", BuilderBlockKind.STORE_GRID, "المتجر الإلكتروني", "أحدث المنتجات", "إتمام الطلب"),
            ),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="stack">
                      <div class="row-between"><h2>🛍️ ${esc(title)}</h2><span class="pill" id="cartBadge">🛒 0</span></div>
                      <div id="prodGrid" class="grid2"></div>
                      <div class="card">
                        <h3>${if (rtl) "سلة التسوق" else "Shopping Cart"}</h3>
                        <div id="cartItems" class="muted">${if (rtl) "السلة فارغة" else "Cart is empty"}</div>
                        <div class="row-between" style="margin-top:10px;">
                          <strong id="cartTotal">$0.00</strong>
                          <button class="btn-primary" onclick="checkout()">${if (rtl) "تأكيد الطلب" else "Checkout"}</button>
                        </div>
                      </div>
                    </div>
                    <script>
                    var products=[{id:1,name:'${if (rtl) "سماعة ذكية Pro" else "Smart Audio Pro"}',price:49},{id:2,name:'${if (rtl) "ساعة رياضية X" else "Sport Watch X"}',price:89},{id:3,name:'${if (rtl) "شاحن سريع 65W" else "Fast Charger 65W"}',price:29},{id:4,name:'${if (rtl) "حقيبة تقنية" else "Tech Backpack"}',price:59}];
                    var cart=[];
                    document.getElementById('prodGrid').innerHTML=products.map(function(p){return '<div class="card"><strong>'+p.name+'</strong><p style="color:${accent};font-weight:700;">$'+p.price+'</p><button class="btn-primary" onclick="addCart('+p.id+')">${if (rtl) "أضف للسلة" else "Add to Cart"}</button></div>';}).join('');
                    function addCart(id){var p=products.find(function(x){return x.id===id;});if(p){cart.push(p);renderCart();}}
                    function renderCart(){document.getElementById('cartBadge').textContent='🛒 '+cart.length;var sum=cart.reduce(function(a,b){return a+b.price;},0);document.getElementById('cartTotal').textContent='$'+sum.toFixed(2);document.getElementById('cartItems').innerHTML=cart.length?cart.map(function(c,i){return '<div class="item-row"><span>'+c.name+' ($'+c.price+')</span><button class="btn-danger" onclick="cart.splice('+i+',1);renderCart();">✕</button></div>';}).join(''):'${if (rtl) "السلة فارغة" else "Cart is empty"}';}
                    function checkout(){if(!cart.length)return alert('${if (rtl) "أضف منتجاً أولاً" else "Add an item first"}');alert('${if (rtl) "تم تسجيل طلبك بنجاح ✓" else "Order confirmed ✓"}');cart=[];renderCart();}
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "blog_news",
            number = 6,
            titleAr = "منصة مقالات ومدونة وأخبار",
            titleEn = "Blog & News Portal",
            descAr = "تصنيفات وبحث فوري وقراءة المقالات كاملة",
            descEn = "Filterable articles, live search & reader modal",
            defaultType = ProjectType.WEBSITE,
            accentHex = "#EC4899",
            defaultBlocks = listOf(VisualBlockItem("n1", BuilderBlockKind.HERO, "مجلة التقنية", "أحدث المقالات", "اقرأ")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="stack">
                      <h2>📰 ${esc(title)}</h2>
                      <input id="q" oninput="drawNews()" placeholder="🔍 ${if (rtl) "ابحث في المقالات..." else "Search articles..."}"/>
                      <div id="posts" class="stack"></div>
                    </div>
                    <script>
                    var posts=[
                      {t:'${if (rtl) "دليل بناء تطبيقات الويب الحديثة" else "Modern Mobile Web Architecture"}',c:'${if (rtl) "تقنية" else "Tech"}',b:'${if (rtl) "تعرف على أفضل ممارسات الأداء وتجربة المستخدم في تطبيقات 2026." else "Best practices for fast responsive mobile experiences."}'},
                      {t:'${if (rtl) "أهمية البصمة والأمان الرقمي" else "Biometric Security Essentials"}',c:'${if (rtl) "أمان" else "Security"}',b:'${if (rtl) "كيف تحمي بيانات المستخدمين عبر المصادقة البيومترية." else "Protect user accounts with seamless biometric verification."}'},
                      {t:'${if (rtl) "مستقبل الذكاء الاصطناعي التوليدي" else "Generative AI on Mobile"}',c:'AI',b:'${if (rtl) "دمج المساعدات الذكية داخل التطبيقات لتحسين الإنتاجية." else "Building smart assistants right inside mobile workflows."}'}
                    ];
                    function drawNews(){var s=(document.getElementById('q').value||'').toLowerCase();document.getElementById('posts').innerHTML=posts.filter(function(p){return p.t.toLowerCase().indexOf(s)>=0||p.b.toLowerCase().indexOf(s)>=0;}).map(function(p){return '<article class="card"><span class="pill">'+p.c+'</span><h3>'+p.t+'</h3><p class="muted">'+p.b+'</p></article>';}).join('');}
                    drawNews();
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "social_feed",
            number = 7,
            titleAr = "تطبيق مجتمع ومنشورات تفاعلية",
            titleEn = "Social Feed & Community",
            descAr = "نشر منشورات جديدة وإعجاب وتفاعل فوري",
            descEn = "Create posts, like toggle & interactive community feed",
            defaultType = ProjectType.APP,
            accentHex = "#6366F1",
            defaultBlocks = listOf(VisualBlockItem("s1", BuilderBlockKind.HERO, "المجتمع", "شارك أفكارك الآن", "نشر")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="stack">
                      <h2>💬 ${esc(title)}</h2>
                      <div class="card row-gap">
                        <input id="postTxt" placeholder="${if (rtl) "بماذا تفكر؟..." else "What's on your mind?..."}" style="flex:1"/>
                        <button class="btn-primary" onclick="addPost()">${if (rtl) "نشر" else "Post"}</button>
                      </div>
                      <div id="feed" class="stack"></div>
                    </div>
                    <script>
                    var feed=[{txt:'${if (rtl) "أهلاً بالجميع في مجتمعنا الجديد!" else "Welcome to our brand new community!"}',likes:12,liked:false}];
                    function addPost(){var v=document.getElementById('postTxt').value.trim();if(!v)return;feed.unshift({txt:v,likes:1,liked:false});document.getElementById('postTxt').value='';drawFeed();}
                    function likePost(i){feed[i].liked=!feed[i].liked;feed[i].likes+=feed[i].liked?1:-1;drawFeed();}
                    function drawFeed(){document.getElementById('feed').innerHTML=feed.map(function(p,i){return '<div class="card"><p>'+p.txt.replace(/</g,'&lt;')+'</p><button class="btn-ghost" onclick="likePost('+i+')">'+(p.liked?'❤️ ':'🤍 ')+p.likes+'</button></div>';}).join('');}
                    drawFeed();
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "mini_game",
            number = 8,
            titleAr = "منشئ لعبة تفاعلية HTML5",
            titleEn = "Neon Reflex Mini-Game",
            descAr = "لعبة سرعة بديهة ونقاط مع أعلى نتيجة محفوظة",
            descEn = "Arcade target tap game with local high score",
            defaultType = ProjectType.APP,
            accentHex = "#F59E0B",
            defaultBlocks = listOf(VisualBlockItem("g1", BuilderBlockKind.HERO, "تحدي النيون", "اصطد الهدف قبل انتهاء الوقت", "ابدأ اللعب")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="card center">
                      <h2>🎮 ${esc(title)}</h2>
                      <div class="row-between"><span>${if (rtl) "النقاط" else "Score"}: <strong id="sc">0</strong></span><span>${if (rtl) "الأعلى" else "Best"}: <strong id="best">0</strong></span></div>
                      <div id="arena" style="position:relative;height:260px;background:#080716;border-radius:16px;margin:14px 0;overflow:hidden;border:1px solid #2D2A5E;">
                        <button id="orb" onclick="hitOrb()" style="position:absolute;width:48px;height:48px;border-radius:50%;border:0;background:${accent};color:#fff;font-size:20px;left:42%;top:42%;cursor:pointer;">★</button>
                      </div>
                      <button class="btn-primary" onclick="resetGame()">↻ ${if (rtl) "إعادة" else "Reset"}</button>
                    </div>
                    <script>
                    var sc=0,best=Number(localStorage.getItem('wf_best')||0);document.getElementById('best').textContent=best;
                    function hitOrb(){sc++;document.getElementById('sc').textContent=sc;if(sc>best){best=sc;localStorage.setItem('wf_best',best);document.getElementById('best').textContent=best;}var o=document.getElementById('orb');o.style.left=Math.floor(Math.random()*78+5)+'%';o.style.top=Math.floor(Math.random()*74+5)+'%';}
                    function resetGame(){sc=0;document.getElementById('sc').textContent=0;}
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "media_player",
            number = 9,
            titleAr = "تطبيق مشغل صوتيات وميديا",
            titleEn = "Audio & Media Player UI",
            descAr = "قائمة مقاطع وتشغيل موجات صوتية Web Audio حقيقية",
            descEn = "Playlist UI + real Web Audio tone synthesizer",
            defaultType = ProjectType.APP,
            accentHex = "#10B981",
            defaultBlocks = listOf(VisualBlockItem("m1", BuilderBlockKind.HERO, "مشغل الصوتيات", "تحكم كامل بالتشغيل", "تشغيل")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="card center">
                      <h2>🎧 ${esc(title)}</h2>
                      <p id="nowPlaying" class="muted">${if (rtl) "اختر مقطوعة للتشغيل" else "Select a track to play"}</p>
                      <div class="stack" style="margin:12px 0;">
                        <button class="item-row" onclick="playTone(440,'Ambient Focus 440Hz')"><span>▶ Ambient Focus</span><span>02:30</span></button>
                        <button class="item-row" onclick="playTone(528,'Calm Harmony 528Hz')"><span>▶ Calm Harmony</span><span>03:15</span></button>
                        <button class="item-row" onclick="playTone(396,'Deep Synth Bass')"><span>▶ Deep Synth</span><span>04:05</span></button>
                      </div>
                      <button class="btn-ghost" onclick="stopTone()">⏹ ${if (rtl) "إيقاف" else "Stop"}</button>
                    </div>
                    <script>
                    var ctx=null,osc=null;
                    function stopTone(){if(osc){try{osc.stop();}catch(e){}osc=null;}document.getElementById('nowPlaying').textContent='${if (rtl) "متوقف" else "Stopped"}';}
                    function playTone(freq,label){stopTone();try{ctx=ctx||new (window.AudioContext||window.webkitAudioContext)();osc=ctx.createOscillator();var g=ctx.createGain();g.gain.value=0.06;osc.frequency.value=freq;osc.connect(g);g.connect(ctx.destination);osc.start();document.getElementById('nowPlaying').textContent='🎵 '+label;}catch(e){document.getElementById('nowPlaying').textContent='🎵 '+label;}}
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "ai_chat_ui",
            number = 10,
            titleAr = "واجهة دردشة ومساعد ذكي",
            titleEn = "Smart AI Chat Interface",
            descAr = "محادثة تفاعلية واقتراحات ردود سريعة",
            descEn = "Interactive chat bubbles with smart instant replies",
            defaultType = ProjectType.APP,
            accentHex = "#3B82F6",
            defaultBlocks = listOf(VisualBlockItem("ai1", BuilderBlockKind.HERO, "المساعد الذكي", "اسأل أي سؤال", "إرسال")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="card">
                      <h2>🤖 ${esc(title)}</h2>
                      <div id="chatLog" style="height:240px;overflow:auto;background:#090818;padding:12px;border-radius:12px;margin-bottom:10px;" class="stack">
                        <div class="pill">${if (rtl) "مرحباً! كيف أساعدك اليوم؟" else "Hello! How can I help today?"}</div>
                      </div>
                      <div class="row-gap">
                        <input id="chatInp" placeholder="${if (rtl) "اكتب رسالتك..." else "Type message..."}" style="flex:1"/>
                        <button class="btn-primary" onclick="sendMsg()">${if (rtl) "إرسال" else "Send"}</button>
                      </div>
                    </div>
                    <script>
                    function sendMsg(){var inp=document.getElementById('chatInp');var v=inp.value.trim();if(!v)return;var log=document.getElementById('chatLog');log.innerHTML+='<div style="align-self:flex-end;background:${accent};padding:8px 12px;border-radius:12px;">'+v.replace(/</g,'&lt;')+'</div>';inp.value='';setTimeout(function(){log.innerHTML+='<div style="align-self:flex-start;background:#1C1940;padding:8px 12px;border-radius:12px;">✓ ${if (rtl) "تم استلام رسالتك: " else "Received: "}'+v.replace(/</g,'&lt;')+'</div>';log.scrollTop=log.scrollHeight;},280);}
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "app_store_portal",
            number = 11,
            titleAr = "بوابة متجر تطبيقات وملفات APK",
            titleEn = "App Store & Downloads Portal",
            descAr = "عرض تطبيقات مع التقييمات والأحجام وأزرار التحميل",
            descEn = "App showcase directory with ratings & install modals",
            defaultType = ProjectType.WEBSITE,
            accentHex = "#8B5CF6",
            defaultBlocks = listOf(VisualBlockItem("st1", BuilderBlockKind.HERO, "متجر التطبيقات", "حمّل أفضل التطبيقات", "تنزيل")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="stack">
                      <h2>📲 ${esc(title)}</h2>
                      <div class="grid2">
                        <div class="card"><h3>WebForge Note</h3><p class="muted">v2.1 • 4.8★ • 12 MB</p><button class="btn-primary" onclick="alert('Downloading APK...')">${if (rtl) "تحميل APK" else "Download"}</button></div>
                        <div class="card"><h3>PDF Pocket</h3><p class="muted">v1.6 • 4.9★ • 8 MB</p><button class="btn-primary" onclick="alert('Downloading APK...')">${if (rtl) "تحميل APK" else "Download"}</button></div>
                      </div>
                    </div>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "payments_pricing",
            number = 12,
            titleAr = "منشئ خطط الأسعار والمدفوعات",
            titleEn = "Pricing & Subscriptions UI",
            descAr = "خطط اشتراك شهرية/سنوية واختيار باقة",
            descEn = "Monthly/annual toggle & interactive plan checkout",
            defaultType = ProjectType.WEBSITE,
            accentHex = "#14B8A6",
            defaultBlocks = listOf(VisualBlockItem("p1", BuilderBlockKind.FEATURES, "خطط الاشتراك", "اختر الباقة المناسبة", "اشتراك")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="stack">
                      <div class="row-between"><h2>💳 ${esc(title)}</h2><button class="btn-ghost" onclick="toggleBilling()">${if (rtl) "تبديل شهري/سنوي" else "Monthly / Yearly"}</button></div>
                      <div class="grid2">
                        <div class="card center"><h3>Starter</h3><strong class="price" data-m="$9" data-y="$79">$9</strong><p class="muted">${if (rtl) "5 مشاريع" else "5 Projects"}</p><button class="btn-primary" onclick="alert('Selected Starter ✓')">${if (rtl) "اختيار" else "Choose"}</button></div>
                        <div class="card center" style="border-color:${accent};"><h3>Pro Studio</h3><strong class="price" data-m="$19" data-y="$169">$19</strong><p class="muted">${if (rtl) "مشاريع غير محدودة" else "Unlimited Projects"}</p><button class="btn-primary" onclick="alert('Selected Pro ✓')">${if (rtl) "اشترك الآن" else "Upgrade"}</button></div>
                      </div>
                    </div>
                    <script>
                    var yearly=false;
                    function toggleBilling(){yearly=!yearly;document.querySelectorAll('.price').forEach(function(el){el.textContent=yearly?el.dataset.y:el.dataset.m;});}
                    </script>
                    """.trimIndent(),
                )
            },
        ),
        SpecializedBuilderPreset(
            id = "menus_modals_ui",
            number = 13,
            titleAr = "منشئ القوائم والنوافذ المنبثقة",
            titleEn = "Menus, Drawers & Modals Kit",
            descAr = "شريط تنقل سحري، قائمة جانبية ونافذة منبثقة",
            descEn = "Drawer menu, modal popup & alert banner components",
            defaultType = ProjectType.WEBSITE,
            accentHex = "#F43F5E",
            defaultBlocks = listOf(VisualBlockItem("u1", BuilderBlockKind.MODAL_CTA, "واجهة النوافذ والقوائم", "قائمة جانبية + نافذة حوار", "فتح النافذة")),
            buildHtml = { title, accent, rtl ->
                wrapShell(
                    title = title,
                    accent = accent,
                    isRtl = rtl,
                    body = """
                    <div class="card center">
                      <h2>🧩 ${esc(title)}</h2>
                      <p class="muted">${if (rtl) "اضغط للأزرار لتجربة القوائم والنوافذ المنبثقة" else "Click below to test interactive modal & menu"}</p>
                      <div class="row-gap" style="justify-content:center;">
                        <button class="btn-primary" onclick="document.getElementById('wfModal').style.display='flex'">${if (rtl) "فتح النافذة المنبثقة" else "Open Modal"}</button>
                      </div>
                    </div>
                    <div id="wfModal" style="display:none;position:fixed;inset:0;background:rgba(0,0,0,.7);align-items:center;justify-content:center;padding:20px;">
                      <div class="card" style="max-width:340px;width:100%;">
                        <h3>✨ ${if (rtl) "نافذة تفاعلية" else "Interactive Dialog"}</h3>
                        <p class="muted">${if (rtl) "يمكنك تخصيص هذه النافذة لأي تنبيه أو نموذج." else "Customize this dialog for confirmations or forms."}</p>
                        <button class="btn-primary" onclick="document.getElementById('wfModal').style.display='none'">${if (rtl) "إغلاق" else "Close"}</button>
                      </div>
                    </div>
                    """.trimIndent(),
                )
            },
        ),
    )

    fun assembleCustomBlocksHtml(
        projectTitle: String,
        accentHex: String,
        isRtl: Boolean,
        blocks: List<VisualBlockItem>,
    ): String {
        val sb = StringBuilder()
        blocks.forEachIndexed { idx, b ->
            when (b.kind) {
                BuilderBlockKind.NAVBAR -> sb.append(
                    """<nav class="wf-nav"><strong>${esc(b.title.ifBlank { projectTitle })}</strong><div class="links"><a href="#sec1">${esc(b.ctaText.ifBlank { if (isRtl) "ابدأ" else "Start" })}</a></div></nav>""",
                )
                BuilderBlockKind.HERO -> sb.append(
                    """<section id="sec$idx" class="wf-hero"><h1>${esc(b.title)}</h1><p>${esc(b.subtitle)}</p>${if (b.ctaText.isNotBlank()) """<a href="#sec${idx + 1}" class="btn-primary">${esc(b.ctaText)}</a>""" else ""}</section>""",
                )
                BuilderBlockKind.STATS -> sb.append(
                    """<section class="grid3"><div class="card kpi"><span class="muted">${esc(b.title)}</span><strong>99.9%</strong></div><div class="card kpi"><span class="muted">${esc(b.subtitle)}</span><strong>+1.2K</strong></div><div class="card kpi"><span class="muted">Rating</span><strong>4.9★</strong></div></section>""",
                )
                BuilderBlockKind.FEATURES -> sb.append(
                    """<section class="grid2"><div class="card"><h3>${esc(b.title)}</h3><p class="muted">${esc(b.subtitle)}</p></div><div class="card"><h3>⚡ Pro</h3><p class="muted">${if (isRtl) "متجاوب وسريع" else "Responsive & fast"}</p></div></section>""",
                )
                BuilderBlockKind.CRUD_LIST -> sb.append(
                    """<section class="card"><h3>${esc(b.title)}</h3><p class="muted">${esc(b.subtitle)}</p><div class="row-gap"><input id="vCrud$idx" placeholder="${if (isRtl) "عنصر جديد" else "New item"}" style="flex:1"/><button class="btn-primary" onclick="(function(){var v=document.getElementById('vCrud$idx').value.trim();if(!v)return;var ul=document.getElementById('vList$idx');ul.innerHTML='<li class=item-row>'+v.replace(/</g,'&lt;')+'</li>'+ul.innerHTML;document.getElementById('vCrud$idx').value='';})()">${esc(b.ctaText.ifBlank { "+" })}</button></div><ul id="vList$idx" style="padding:0;list-style:none;" class="stack"></ul></section>""",
                )
                BuilderBlockKind.STORE_GRID -> sb.append(
                    """<section class="card"><h3>${esc(b.title)}</h3><p class="muted">${esc(b.subtitle)}</p><button class="btn-primary" onclick="alert('${escJs(b.ctaText)} ✓')">${esc(b.ctaText.ifBlank { if (isRtl) "أضف للسلة" else "Add to Cart" })}</button></section>""",
                )
                BuilderBlockKind.CHART_PANEL -> sb.append(
                    """<section class="card"><h3>${esc(b.title)}</h3><p class="muted">${esc(b.subtitle)}</p><div style="display:flex;align-items:flex-end;gap:8px;height:90px;padding-top:10px;"><div style="flex:1;height:55%;background:$accentHex;border-radius:6px;"></div><div style="flex:1;height:85%;background:$accentHex;border-radius:6px;"></div><div style="flex:1;height:68%;background:$accentHex;border-radius:6px;"></div><div style="flex:1;height:95%;background:#34E0A1;border-radius:6px;"></div></div></section>""",
                )
                BuilderBlockKind.CONTACT_FORM -> sb.append(
                    """<form class="card stack" onsubmit="event.preventDefault();alert('${if (isRtl) "تم الإرسال ✓" else "Sent ✓"}');"><h3>${esc(b.title)}</h3><input required placeholder="${if (isRtl) "الاسم" else "Name"}"/><input type="email" required placeholder="${if (isRtl) "البريد" else "Email"}"/><button class="btn-primary" type="submit">${esc(b.ctaText.ifBlank { if (isRtl) "إرسال" else "Send" })}</button></form>""",
                )
                BuilderBlockKind.MODAL_CTA -> sb.append(
                    """<section class="card center"><h3>${esc(b.title)}</h3><p class="muted">${esc(b.subtitle)}</p><button class="btn-primary" onclick="alert('${escJs(b.title)}')">${esc(b.ctaText.ifBlank { if (isRtl) "فتح" else "Open" })}</button></section>""",
                )
                BuilderBlockKind.FOOTER -> sb.append(
                    """<footer class="wf-footer"><strong>${esc(b.title)}</strong><p class="muted">${esc(b.subtitle)}</p></footer>""",
                )
            }
        }
        return wrapShell(
            title = projectTitle.ifBlank { "WebForge App" },
            accent = accentHex,
            isRtl = isRtl,
            body = sb.toString(),
        )
    }

    private fun wrapShell(
        title: String,
        accent: String,
        isRtl: Boolean,
        body: String,
    ): String {
        val dir = if (isRtl) "rtl" else "ltr"
        val lang = if (isRtl) "ar" else "en"
        return """
            <!DOCTYPE html>
            <html lang="$lang" dir="$dir">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>${esc(title)}</title>
              <style>
                :root { --accent: $accent; --bg: #0C0A20; --card: #161435; --text: #F4F6FF; --muted: #A8AED8; --border: #2F2A62; }
                * { box-sizing: border-box; }
                body { margin: 0; padding: 18px; background: var(--bg); color: var(--text); font-family: system-ui, -apple-system, sans-serif; line-height: 1.55; }
                .wrap { max-width: 820px; margin: 0 auto; display: flex; flex-direction: column; gap: 14px; }
                .card { background: var(--card); border: 1px solid var(--border); border-radius: 18px; padding: 16px; }
                .wf-nav { display: flex; justify-content: space-between; align-items: center; padding: 14px 18px; background: var(--card); border: 1px solid var(--border); border-radius: 16px; }
                .wf-nav .links { display: flex; gap: 14px; }
                .wf-nav a { color: var(--muted); text-decoration: none; font-weight: 600; font-size: 14px; }
                .wf-hero { text-align: center; padding: 34px 18px; border-radius: 22px; background: linear-gradient(135deg, var(--accent), #00C6FF); color: #fff; }
                .wf-hero h1 { margin: 8px 0; font-size: 26px; }
                .pill { display: inline-block; padding: 4px 12px; border-radius: 999px; background: rgba(255,255,255,.15); font-size: 12px; font-weight: 700; }
                .grid2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 12px; }
                .grid3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 12px; }
                .stack { display: flex; flex-direction: column; gap: 10px; }
                .row-gap { display: flex; gap: 8px; align-items: center; }
                .row-between { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
                .item-row { display: flex; justify-content: space-between; align-items: center; padding: 10px 12px; border-radius: 12px; background: #0E0C26; border: 1px solid var(--border); color: var(--text); width: 100%; }
                .kpi { display: flex; flex-direction: column; gap: 4px; text-align: center; }
                .kpi strong { font-size: 22px; color: var(--accent); }
                .center { text-align: center; }
                .muted { color: var(--muted); font-size: 13px; }
                input, textarea { padding: 11px 12px; border-radius: 12px; border: 1px solid var(--border); background: #0A081A; color: var(--text); font-size: 14px; }
                .btn-primary { display: inline-block; padding: 11px 18px; border: 0; border-radius: 12px; background: var(--accent); color: #fff; font-weight: 700; text-decoration: none; cursor: pointer; }
                .btn-ghost { padding: 8px 14px; border-radius: 10px; border: 1px solid var(--border); background: transparent; color: var(--text); cursor: pointer; font-weight: 600; }
                .btn-danger { padding: 6px 10px; border: 0; border-radius: 8px; background: rgba(244,63,94,.2); color: #FB7185; cursor: pointer; }
                .tabs { display: flex; gap: 8px; margin-bottom: 12px; }
                .tab { flex: 1; padding: 9px; border-radius: 10px; border: 1px solid var(--border); background: transparent; color: var(--muted); cursor: pointer; font-weight: 700; }
                .tab.active { background: var(--accent); color: #fff; border-color: var(--accent); }
                .wf-footer { text-align: center; padding: 16px; border-top: 1px solid var(--border); margin-top: 8px; }
              </style>
            </head>
            <body>
              <div class="wrap">
                $body
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun esc(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun escJs(s: String): String =
        s.replace("\\", "\\\\").replace("'", "\\'")
}
