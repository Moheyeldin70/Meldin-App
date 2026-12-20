package com.example.data.taxonomy

import com.example.data.model.CategoryItem
import com.example.data.model.SubcategoryItem

/**
 * Complete hierarchical knowledge taxonomy for Meldin 2.0 (Categories A–T).
 * Strictly educational, scientific, linguistic, technical, and professional content.
 * Excludes gaming and meaningless entertainment categories.
 */
object DefaultTaxonomy {

    private fun sub(id: String, name: String, nameAr: String, parentId: String = "") =
        SubcategoryItem(id = id, name = name, nameAr = nameAr, parentId = parentId, active = true)

    val languageSkillSubcategories: List<SubcategoryItem> = listOf(
        sub("lang_grammar", "Grammar", "القواعد"),
        sub("lang_vocabulary", "Vocabulary", "المفردات"),
        sub("lang_reading", "Reading", "القراءة"),
        sub("lang_writing", "Writing", "الكتابة"),
        sub("lang_listening", "Listening", "الاستماع"),
        sub("lang_speaking", "Speaking", "التحدث"),
        sub("lang_translation", "Translation", "الترجمة"),
        sub("lang_linguistics", "Linguistics", "اللسانيات")
    )

    val categories: List<CategoryItem> = listOf(
        CategoryItem(
            id = "education",
            name = "Education",
            nameAr = "التعليم",
            description = "Study methods, teaching, exams, and academic resources.",
            iconName = "school",
            sortOrder = 1,
            subcategories = listOf(
                sub("edu_general", "General Education", "التعليم العام"),
                sub("edu_study_skills", "Study Skills", "مهارات المذاكرة"),
                sub("edu_research", "Academic Research", "البحث الأكاديمي"),
                sub("edu_exams", "Exams & Preparation", "الاختبارات والتحضير"),
                sub("edu_teaching", "Teaching", "التدريس"),
                sub("edu_resources", "Educational Resources", "المصادر التعليمية")
            )
        ),
        CategoryItem(
            id = "mathematics",
            name = "Mathematics",
            nameAr = "الرياضيات",
            description = "Algebra, geometry, calculus, statistics, and discrete math.",
            iconName = "calculate",
            sortOrder = 2,
            subcategories = listOf(
                sub("math_general", "General Mathematics", "الرياضيات العامة"),
                sub("math_algebra", "Algebra", "الجبر"),
                sub("math_geometry", "Geometry", "الهندسة الرياضية"),
                sub("math_trig", "Trigonometry", "حساب المثلثات"),
                sub("math_calculus", "Calculus", "التفاضل والتكامل"),
                sub("math_stats", "Statistics", "الإحصاء"),
                sub("math_prob", "Probability", "الاحتمالات"),
                sub("math_number_theory", "Number Theory", "نظرية الأعداد"),
                sub("math_linear_algebra", "Linear Algebra", "الجبر الخطي"),
                sub("math_discrete", "Discrete Mathematics", "الرياضيات المتقطعة")
            )
        ),
        CategoryItem(
            id = "physics",
            name = "Physics",
            nameAr = "الفيزياء",
            description = "Mechanics, thermodynamics, quantum physics, and astrophysics.",
            iconName = "bolt",
            sortOrder = 3,
            subcategories = listOf(
                sub("phys_general", "General Physics", "الفيزياء العامة"),
                sub("phys_mechanics", "Classical Mechanics", "الميكانيكا الكلاسيكية"),
                sub("phys_thermo", "Thermodynamics", "الديناميكا الحرارية"),
                sub("phys_electro", "Electromagnetism", "الكهرومغناطيسية"),
                sub("phys_optics", "Optics", "البصريات"),
                sub("phys_quantum", "Quantum Physics", "فيزياء الكم"),
                sub("phys_nuclear", "Nuclear Physics", "الفيزياء النووية"),
                sub("phys_astro", "Astrophysics", "الفيزياء الفلكية"),
                sub("phys_relativity", "Relativity", "النسبية")
            )
        ),
        CategoryItem(
            id = "chemistry",
            name = "Chemistry",
            nameAr = "الكيمياء",
            description = "Organic, inorganic, physical, analytical, and biochemistry.",
            iconName = "science",
            sortOrder = 4,
            subcategories = listOf(
                sub("chem_general", "General Chemistry", "الكيمياء العامة"),
                sub("chem_organic", "Organic Chemistry", "الكيمياء العضوية"),
                sub("chem_inorganic", "Inorganic Chemistry", "الكيمياء غير العضوية"),
                sub("chem_physical", "Physical Chemistry", "الكيمياء الفيزيائية"),
                sub("chem_analytical", "Analytical Chemistry", "الكيمياء التحليلية"),
                sub("chem_biochem", "Biochemistry", "الكيمياء الحيوية")
            )
        ),
        CategoryItem(
            id = "biology",
            name = "Biology",
            nameAr = "الأحياء",
            description = "Genetics, microbiology, botany, zoology, and ecology.",
            iconName = "biotech",
            sortOrder = 5,
            subcategories = listOf(
                sub("bio_general", "General Biology", "الأحياء العامة"),
                sub("bio_genetics", "Genetics", "علم الوراثة"),
                sub("bio_micro", "Microbiology", "الأحياء الدقيقة"),
                sub("bio_botany", "Botany", "علم النبات"),
                sub("bio_zoology", "Zoology", "علم الحيوان"),
                sub("bio_ecology", "Ecology", "علم البيئة"),
                sub("bio_molecular", "Molecular Biology", "الأحياء الجزيئية"),
                sub("bio_biotech", "Biotechnology", "التقنية الحيوية")
            )
        ),
        CategoryItem(
            id = "languages",
            name = "Languages",
            nameAr = "اللغات",
            description = "World languages and linguistic skills.",
            iconName = "translate",
            sortOrder = 6,
            subcategories = listOf(
                sub("lang_en", "English", "الإنجليزية"),
                sub("lang_ja", "Japanese", "اليابانية"),
                sub("lang_zh", "Chinese", "الصينية"),
                sub("lang_ar", "Arabic", "العربية"),
                sub("lang_fr", "French", "الفرنسية"),
                sub("lang_de", "German", "الألمانية"),
                sub("lang_es", "Spanish", "الإسبانية"),
                sub("lang_ko", "Korean", "الكورية"),
                sub("lang_it", "Italian", "الإيطالية"),
                sub("lang_ru", "Russian", "الروسية"),
                sub("lang_other", "Other Languages", "لغات أخرى")
            ) + languageSkillSubcategories
        ),
        CategoryItem(
            id = "programming",
            name = "Programming & Coding",
            nameAr = "البرمجة",
            description = "Languages and practical coding guides.",
            iconName = "code",
            sortOrder = 7,
            subcategories = listOf(
                sub("prog_python", "Python", "Python"),
                sub("prog_js", "JavaScript", "JavaScript"),
                sub("prog_ts", "TypeScript", "TypeScript"),
                sub("prog_kotlin", "Kotlin", "Kotlin"),
                sub("prog_java", "Java", "Java"),
                sub("prog_c", "C", "C"),
                sub("prog_cpp", "C++", "C++"),
                sub("prog_csharp", "C#", "C#"),
                sub("prog_swift", "Swift", "Swift"),
                sub("prog_php", "PHP", "PHP"),
                sub("prog_go", "Go", "Go"),
                sub("prog_rust", "Rust", "Rust"),
                sub("prog_sql", "SQL", "SQL")
            )
        ),
        CategoryItem(
            id = "web_development",
            name = "Web Development",
            nameAr = "تطوير الويب",
            description = "Frontend, backend, APIs, React, Next.js, and web security.",
            iconName = "web",
            sortOrder = 8,
            subcategories = listOf(
                sub("web_html", "HTML", "HTML"),
                sub("web_css", "CSS", "CSS"),
                sub("web_js", "JavaScript", "JavaScript"),
                sub("web_frontend", "Frontend", "الواجهات الأمامية"),
                sub("web_backend", "Backend", "الخدمات الخلفية"),
                sub("web_fullstack", "Full Stack", "تطوير متكامل"),
                sub("web_react", "React", "React"),
                sub("web_nextjs", "Next.js", "Next.js"),
                sub("web_apis", "APIs", "واجهات البرمجة APIs"),
                sub("web_security", "Web Security", "أمن الويب")
            )
        ),
        CategoryItem(
            id = "computer_science",
            name = "Computer Science",
            nameAr = "علوم الحاسوب",
            description = "Algorithms, AI, ML, cybersecurity, networks, and systems.",
            iconName = "memory",
            sortOrder = 9,
            subcategories = listOf(
                sub("cs_algorithms", "Algorithms", "الخوارزميات"),
                sub("cs_data_structures", "Data Structures", "هياكل البيانات"),
                sub("cs_os", "Operating Systems", "أنظمة التشغيل"),
                sub("cs_networks", "Computer Networks", "الشبكات"),
                sub("cs_databases", "Databases", "قواعد البيانات"),
                sub("cs_se", "Software Engineering", "هندسة البرمجيات"),
                sub("cs_security", "Cybersecurity", "الأمن السيبراني"),
                sub("cs_ai", "Artificial Intelligence", "الذكاء الاصطناعي"),
                sub("cs_ml", "Machine Learning", "تعلم الآلة"),
                sub("cs_cloud", "Cloud Computing", "الحوسبة السحابية")
            )
        ),
        CategoryItem(
            id = "technology",
            name = "Technology",
            nameAr = "التقنية",
            description = "Mobile development, hardware, robotics, and IoT.",
            iconName = "devices",
            sortOrder = 10,
            subcategories = listOf(
                sub("tech_android", "Android Development", "تطوير أندرويد"),
                sub("tech_ios", "iOS Development", "تطوير iOS"),
                sub("tech_software", "Software", "البرمجيات"),
                sub("tech_hardware", "Hardware", "العتاد"),
                sub("tech_electronics", "Electronics", "الإلكترونيات"),
                sub("tech_robotics", "Robotics", "الروبوتات"),
                sub("tech_iot", "Internet of Things", "إنترنت الأشياء"),
                sub("tech_research", "Technology Research", "أبحاث التقنية")
            )
        ),
        CategoryItem(
            id = "medicine_health",
            name = "Medicine & Health Sciences",
            nameAr = "الطب والعلوم الصحية",
            description = "Anatomy, physiology, pharmacology, and public health.",
            iconName = "local_hospital",
            sortOrder = 11,
            subcategories = listOf(
                sub("med_anatomy", "Anatomy", "التشريح"),
                sub("med_physiology", "Physiology", "وظائف الأعضاء"),
                sub("med_pharmacology", "Pharmacology", "علم الأدوية"),
                sub("med_pathology", "Pathology", "علم الأمراض"),
                sub("med_research", "Medical Research", "البحث الطبي"),
                sub("med_public_health", "Public Health", "الصحة العامة"),
                sub("med_nutrition", "Nutrition Science", "علوم التغذية")
            )
        ),
        CategoryItem(
            id = "engineering",
            name = "Engineering",
            nameAr = "الهندسة",
            description = "Mechanical, electrical, civil, chemical, computer, and aerospace.",
            iconName = "engineering",
            sortOrder = 12,
            subcategories = listOf(
                sub("eng_mechanical", "Mechanical Engineering", "الهندسة الميكانيكية"),
                sub("eng_electrical", "Electrical Engineering", "الهندسة الكهربائية"),
                sub("eng_civil", "Civil Engineering", "الهندسة المدنية"),
                sub("eng_chemical", "Chemical Engineering", "الهندسة الكيميائية"),
                sub("eng_computer", "Computer Engineering", "هندسة الحاسوب"),
                sub("eng_aerospace", "Aerospace Engineering", "هندسة الطيران والفضاء")
            )
        ),
        CategoryItem(
            id = "business_economics",
            name = "Business & Economics",
            nameAr = "الأعمال والاقتصاد",
            description = "Economics, finance, management, entrepreneurship, and strategy.",
            iconName = "trending_up",
            sortOrder = 13,
            subcategories = listOf(
                sub("biz_micro", "Microeconomics", "الاقتصاد الجزئي"),
                sub("biz_macro", "Macroeconomics", "الاقتصاد الكلي"),
                sub("biz_finance", "Finance & Accounting", "المالية والمحاسبة"),
                sub("biz_management", "Management", "الإدارة"),
                sub("biz_entrepreneurship", "Entrepreneurship", "ريادة الأعمال"),
                sub("biz_marketing", "Marketing & Strategy", "التسويق والاستراتيجية")
            )
        ),
        CategoryItem(
            id = "history",
            name = "History",
            nameAr = "التاريخ",
            description = "World history, ancient civilizations, and historical research.",
            iconName = "history_edu",
            sortOrder = 14,
            subcategories = listOf(
                sub("hist_ancient", "Ancient History", "التاريخ القديم"),
                sub("hist_medieval", "Medieval History", "العصور الوسطى"),
                sub("hist_modern", "Modern History", "التاريخ الحديث"),
                sub("hist_science", "History of Science", "تاريخ العلوم"),
                sub("hist_arch", "Archaeology", "علم الآثار")
            )
        ),
        CategoryItem(
            id = "geography_earth",
            name = "Geography & Earth Sciences",
            nameAr = "الجغرافيا وعلوم الأرض",
            description = "Geology, meteorology, cartography, and climate science.",
            iconName = "public",
            sortOrder = 15,
            subcategories = listOf(
                sub("geo_physical", "Physical Geography", "الجغرافيا الطبيعية"),
                sub("geo_human", "Human Geography", "الجغرافيا البشرية"),
                sub("geo_geology", "Geology", "الجيولوجيا"),
                sub("geo_climate", "Climate Science", "علوم المناخ"),
                sub("geo_ocean", "Oceanography", "علوم البحار")
            )
        ),
        CategoryItem(
            id = "philosophy_logic",
            name = "Philosophy & Logic",
            nameAr = "الفلسفة والمنطق",
            description = "Critical thinking, ethics, epistemology, and formal logic.",
            iconName = "psychology",
            sortOrder = 16,
            subcategories = listOf(
                sub("phil_logic", "Formal Logic", "المنطق الصوري"),
                sub("phil_ethics", "Ethics", "الأخلاق"),
                sub("phil_critical", "Critical Thinking", "التفكير النقدي"),
                sub("phil_epistemology", "Epistemology", "نظرية المعرفة"),
                sub("phil_history", "History of Philosophy", "تاريخ الفلسفة")
            )
        ),
        CategoryItem(
            id = "psychology",
            name = "Psychology & Cognitive Science",
            nameAr = "علم النفس والعلوم المعرفية",
            description = "Learning science, neuroscience, memory, and behavioral research.",
            iconName = "self_improvement",
            sortOrder = 17,
            subcategories = listOf(
                sub("psy_cognitive", "Cognitive Science", "العلوم المعرفية"),
                sub("psy_neuro", "Neuroscience", "علم الأعصاب"),
                sub("psy_learning", "Learning & Memory", "التعلم والذاكرة"),
                sub("psy_developmental", "Developmental Psychology", "علم النفس النمائي"),
                sub("psy_social", "Social Psychology", "علم النفس الاجتماعي")
            )
        ),
        CategoryItem(
            id = "literature_writing",
            name = "Literature & Writing",
            nameAr = "الأدب والكتابة",
            description = "Academic writing, literary analysis, rhetoric, and journalism.",
            iconName = "menu_book",
            sortOrder = 18,
            subcategories = listOf(
                sub("lit_analysis", "Literary Analysis", "التحليل الأدبي"),
                sub("lit_academic", "Academic Writing", "الكتابة الأكاديمية"),
                sub("lit_rhetoric", "Rhetoric & Composition", "البلاغة والإنشاء"),
                sub("lit_world", "World Literature", "الأدب العالمي"),
                sub("lit_journalism", "Journalism", "الصحافة")
            )
        ),
        CategoryItem(
            id = "design_architecture",
            name = "Design & Architecture",
            nameAr = "التصميم والعمارة",
            description = "UX/UI design, industrial design, typography, and urban planning.",
            iconName = "architecture",
            sortOrder = 19,
            subcategories = listOf(
                sub("des_ux", "UX & UI Design", "تصميم تجربة وواجهة المستخدم"),
                sub("des_typography", "Typography", "فن الخطوط والتايبوغرافي"),
                sub("des_industrial", "Industrial Design", "التصميم الصناعي"),
                sub("des_architecture", "Architecture", "العمارة"),
                sub("des_urban", "Urban Planning", "التخطيط العمراني")
            )
        ),
        CategoryItem(
            id = "law_civics",
            name = "Law, Policy & Research",
            nameAr = "القانون والسياسات والبحث",
            description = "Constitutional law, public policy, ethics, and research methodology.",
            iconName = "gavel",
            sortOrder = 20,
            subcategories = listOf(
                sub("law_constitutional", "Constitutional Law", "القانون الدستوري"),
                sub("law_international", "International Law", "القانون الدولي"),
                sub("law_ip", "Intellectual Property", "الملكية الفكرية"),
                sub("law_policy", "Public Policy", "السياسات العامة"),
                sub("law_methodology", "Research Methodology", "منهجية البحث العلمي")
            )
        )
    )

    fun findCategory(idOrName: String, source: List<CategoryItem> = categories): CategoryItem? {
        val needle = idOrName.trim().lowercase()
        return source.firstOrNull {
            it.resolvedId().lowercase() == needle ||
                it.name.lowercase() == needle ||
                it.nameAr.lowercase() == needle
        }
    }

    fun searchCategories(query: String, source: List<CategoryItem> = categories): List<CategoryItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return source.filter { it.active }
        return source.filter { cat ->
            cat.active && (
                cat.name.lowercase().contains(q) ||
                    cat.nameAr.lowercase().contains(q) ||
                    cat.description.lowercase().contains(q) ||
                    cat.subcategories.any {
                        it.active && (it.name.lowercase().contains(q) || it.nameAr.lowercase().contains(q))
                    }
                )
        }
    }

    fun searchSubcategories(
        category: CategoryItem,
        query: String
    ): List<SubcategoryItem> {
        val q = query.trim().lowercase()
        val active = category.subcategories.filter { it.active }
        if (q.isEmpty()) return active
        return active.filter {
            it.name.lowercase().contains(q) || it.nameAr.lowercase().contains(q)
        }
    }
}
