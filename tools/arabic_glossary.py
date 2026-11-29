#!/usr/bin/env python3
"""Inline Arabic glosses for difficult technical / financial terms in docs.

  python3 tools/arabic_glossary.py apply            # whole repo: Java comments + Markdown prose
  python3 tools/arabic_glossary.py apply FILE...    # only these files
  python3 tools/arabic_glossary.py check            # list files that would change (exit 1 if any)

Rules:
  * Only terms in GLOSSARY get a gloss: hard concepts and advanced terminology, never everyday words or basic
    programming vocabulary.
  * The gloss is inserted right after the FIRST occurrence of the term in each file, as " (Arabic)".
  * Java: only inside comments. Never inside code, {@code ...}, {@link ...}, <pre> blocks or HTML tags.
  * Markdown: only prose. Never inside fenced code / mermaid blocks, inline `code`, link targets, URLs or headings
    (headings are skipped so anchor links keep working).
  * Idempotent: a term whose gloss already appears in the file is skipped.
"""
import os
import re
import sys

# (regex for the term, Arabic gloss, case_sensitive). Longer / more specific terms first.
GLOSSARY = [
    # ---- added: finance, payments and compliance ----------------------------------------------------------------
    (r"back-valued postings?", "قيد مُرحَّل بتاريخ قيمة سابق، يعيد احتساب كل الأرصدة بعده", False),
    (r"fee waivers?", "إعفاء من الرسوم عند تحقق شرط مثل حد أدنى للرصيد", False),
    (r"quiet days?", "أيام بلا حركة على الحساب، يُرحَّل فيها رصيد اليوم السابق", False),
    (r"booking dates?", "تاريخ التسجيل في الدفاتر، وقد يختلف عن تاريخ القيمة", False),
    (r"postings?", "ترحيل: قيد يُسجَّل على حساب في الدفتر", False),
    (r"end-of-day", "نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات", False),
    (r"cut-?off times?", "الموعد النهائي اليومي لقبول المعاملات", False),
    (r"standing orders?", "أمر دفع دوري ثابت ينفذه البنك تلقائياً", False),
    (r"correspondent bank(?:s|ing)?", "البنك المراسل الذي يمرر التحويلات الدولية", False),
    (r"liquidity", "السيولة: توفر النقد للوفاء بالالتزامات", False),
    (r"(?:credit|risk|FX|net) exposure|exposure(?= limits?| and position)", "حجم التعرض للمخاطر", False),
    (r"credit limits?", "حد الائتمان الأقصى المسموح", False),
    (r"(?:card )?authori[sz]ation holds?|card authori[sz]ations?|pre-authori[sz]ations?", "تفويض البطاقة: حجز المبلغ مؤقتاً قبل التحصيل", False),
    (r"capture(?= before| the funds| the payment| after)|captured funds", "التحصيل: أخذ المبلغ المحجوز فعلياً", False),
    (r"acquir(?:er|ing bank)s?", "بنك التاجر الذي يحصّل مدفوعات البطاقات", False),
    (r"card issuers?|issuing banks?|issuer(?= response| declines)", "البنك المُصدر لبطاقة العميل", False),
    (r"interchange(?: fees?)?", "رسوم التبادل بين بنك التاجر وبنك حامل البطاقة", False),
    (r"card schemes?", "شبكة البطاقات مثل Visa وMastercard", False),
    (r"remittances?", "حوالة مالية، غالباً دولية", False),
    (r"beneficiar(?:y|ies)", "المستفيد الذي يستلم الأموال", False),
    (r"payees?", "المستفيد من الدفعة", False),
    (r"payers?", "الطرف الدافع", False),
    (r"debtors?", "المدين: الطرف الذي تُخصم منه الأموال", False),
    (r"creditors?", "الدائن: الطرف الذي تُضاف إليه الأموال", False),
    (r"counterpart(?:y|ies)", "الطرف المقابل في المعاملة", False),
    (r"ISO 20022", "المعيار الدولي لرسائل المدفوعات المالية", True),
    (r"pacs\.008", "رسالة تحويل دائن بين البنوك ضمن معيار ISO 20022", False),
    (r"mid-market(?: rates?)?", "السعر الوسطي بين سعري الشراء والبيع", False),
    (r"mark-?ups?", "هامش يُضاف إلى السعر كربح", False),
    (r"(?:FX|currency) hedg(?:e|es|ing)", "التحوّط من تقلبات أسعار العملات", False),
    (r"day[- ]count(?: conventions?)?", "قاعدة احتساب عدد أيام الفائدة مثل ACT/365", False),
    (r"prorat(?:ion|ed|ing)", "احتساب نسبي حسب المدة المستخدمة", False),
    (r"dunning", "مطالبات تحصيل متكررة للمدفوعات المتأخرة", False),
    (r"grace periods?", "فترة سماح قبل فرض العقوبة أو الإيقاف", False),
    (r"regulatory reporting", "التقارير الإلزامية للجهات الرقابية", False),
    (r"\bPEPs?\b", "شخص معرّض سياسياً يتطلب تدقيقاً إضافياً", True),
    (r"beneficial owner(?:s|ship)?", "المالك المستفيد الحقيقي خلف الشركة", False),
    (r"smurfing", "تقسيم المبالغ عبر أشخاص كثيرين لغسل الأموال", False),
    (r"risk scores?", "درجة المخاطر المحسوبة للمعاملة", False),
    (r"(?:token|card) vaults?", "خزنة آمنة تحفظ بيانات البطاقات الحقيقية", False),
    (r"\bHSMs?\b", "وحدة أمان عتادية لحفظ المفاتيح التشفيرية", True),
    (r"Luhn(?: check(?:sum)?| algorithm)?", "خوارزمية لون للتحقق من صحة رقم البطاقة", False),
    (r"mod-97", "التحقق من IBAN بباقي القسمة على 97", False),
    (r"nonces?", "رقم يُستخدم مرة واحدة فقط لمنع إعادة الإرسال", False),
    (r"\bHMAC\b", "توقيع بمفتاح سري يثبت سلامة الرسالة ومصدرها", True),
    (r"constant-time", "بزمن ثابت لا يكشف معلومات عبر التوقيت", False),
    (r"least privilege", "أقل صلاحيات لازمة لأداء المهمة", False),
    (r"replay(?:ed)? attacks?", "هجوم يعيد إرسال طلب صالح قديم", False),
    # ---- added: operations and distributed systems --------------------------------------------------------------
    (r"\bSLAs?\b", "اتفاقية مستوى الخدمة مع العميل", True),
    (r"\bSLOs?\b", "هدف مستوى الخدمة الداخلي مثل زمن الاستجابة", True),
    (r"\bp99\b", "المئين 99: زمن أبطأ 1٪ من الطلبات", True),
    (r"observability", "قابلية المراقبة عبر السجلات والمقاييس والتتبع", False),
    (r"\bMDC\b", "سياق تشخيصي يُضاف تلقائياً لكل سطر سجل", True),
    (r"clock skew", "اختلاف التوقيت بين ساعات الخوادم", False),
    (r"leases?", "عقد مؤقت يمنح صاحبه القفل لمدة محددة", False),
    (r"\bTTLs?\b", "مدة الصلاحية قبل الحذف التلقائي", True),
    (r"change data capture|CDC", "التقاط تغييرات قاعدة البيانات وبثها كأحداث", False),
    (r"hot keys?|hot spots?", "مفتاح ساخن يتلقى معظم الحمل", False),
    (r"snapshot isolation", "عزل اللقطة: كل معاملة ترى نسخة ثابتة من البيانات", False),
    (r"isolation levels?", "مستوى عزل المعاملات في قاعدة البيانات", False),
    (r"unique constraints?", "قيد تفرّد يمنع تكرار القيمة في قاعدة البيانات", False),
    (r"graceful shutdown", "إيقاف منظم بعد إنهاء العمل الجاري", False),
    (r"failover", "التحويل التلقائي إلى نظام احتياطي عند العطل", False),
    (r"feature flags?|kill switch(?:es)?", "مفتاح لتفعيل ميزة أو إيقافها دون نشر جديد", False),
    (r"orphan(?:ed|s)?", "يتيم: متروك بلا مالك أو متابعة", False),
    (r"append-only", "إلحاق فقط: لا تعديل ولا حذف", False),
    (r"dedup(?:lication|e|ed|ing)?", "إزالة التكرار", False),
    (r"out-of-order", "وصول الأحداث بغير ترتيبها الأصلي", False),
    # ---- added: JVM and Java language ---------------------------------------------------------------------------
    (r"monomorphic", "استدعاء يرى نوعاً واحداً فقط فيسهل تضمينه", False),
    (r"megamorphic", "استدعاء يرى أنواعاً كثيرة فيمنع التضمين", False),
    (r"tiered compilation", "ترجمة متدرجة: مفسّر ثم C1 ثم C2 للشيفرة الساخنة", False),
    (r"\bG1\b", "جامع القمامة الافتراضي بهدف لزمن التوقف", True),
    (r"\bZGC\b", "جامع قمامة بتوقفات أقل من ميلي ثانية", True),
    (r"old generation|young generation|promot(?:ion|ed) to (?:the )?old", "أجيال الكومة: الكائنات الباقية تُنقل للجيل القديم", False),
    (r"intrinsic locks?", "القفل الضمني لكل كائن المستخدم مع synchronized", False),
    (r"cache-line padding", "حشو لوضع المتغيرات في أسطر ذاكرة مختلفة", False),
    (r"bridge methods?", "دالة جسر يولدها المترجم بسبب محو الأنواع", False),
    (r"super type tokens?", "رمز نوع يحفظ النوع العام الكامل عبر صنف فرعي مجهول", False),
    (r"type tokens?", "تمرير كائن Class لاسترجاع النوع وقت التشغيل", False),
    (r"recursive (?:type )?bounds?|self-types?", "قيد نوعي يشير إلى النوع نفسه", False),
    (r"heterogeneous containers?", "حاوية تحفظ أنواعاً مختلفة بأمان عبر مفاتيح Class", False),
    (r"varargs", "معاملات متغيرة العدد", False),
    (r"telescoping(?: constructors?)?", "منشئات متتالية بعدد معاملات متزايد يصعب قراءتها", False),
    (r"static factor(?:y|ies)(?: methods?)?", "دالة إنشاء ثابتة بدل المنشئ", False),
    (r"finali[sz]ers?", "دالة إنهاء قديمة لا يُضمن تنفيذها", False),
    (r"\bCleaners?\b", "منظّف يعمل بعد أن يصبح الكائن غير مستخدم", True),
    (r"deep cop(?:y|ies)", "نسخ عميق يشمل الكائنات الداخلية", False),
    (r"shallow cop(?:y|ies)", "نسخ سطحي: الكائنات الداخلية مشتركة", False),
    (r"copy constructors?", "منشئ يأخذ كائناً من النوع نفسه وينسخه", False),
    (r"functional interfaces?", "واجهة بدالة مجردة واحدة تُستخدم مع lambda", False),
    (r"method references?", "مرجع دالة مثل Type::method", False),
    (r"stateless", "عديم الحالة", False),
    (r"stateful", "يحتفظ بحالة بين الاستدعاءات", False),
    (r"spliterators?", "مقسّم يجزّئ المصدر للمعالجة المتوازية", False),
    (r"associative(?:ity)?", "تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة", False),
    (r"commutative", "تبديلي: ترتيب المعاملين لا يغيّر النتيجة", False),
    # ---- concurrency & memory model ------------------------------------------------------------------------------
    (r"happens-before", "علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر", False),
    (r"race conditions?", "حالة تسابق: النتيجة تعتمد على توقيت الخيوط", False),
    (r"lost updates?", "تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر", False),
    (r"deadlocks?", "جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر", False),
    (r"livelocks?", "انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار", False),
    (r"starvation", "تجويع: خيط لا يحصل على المورد أبداً", False),
    (r"memory visibility", "رؤية التغييرات في الذاكرة بين الخيوط", False),
    (r"safe publication", "نشر آمن: يرى الخيط الآخر الكائن مكتمل البناء", False),
    (r"unsafe publication", "نشر غير آمن: قد يُرى الكائن نصف مبني", False),
    (r"(?:instruction|compiler|CPU|memory) reordering|reordering (?:by|of) (?:the )?(?:compiler|CPU|JIT|instructions)", "إعادة ترتيب التعليمات من المترجم أو المعالج", False),
    (r"memory (?:barriers?|fences?)", "حاجز ذاكرة يمنع إعادة الترتيب", False),
    (r"atomicity", "الذرّية: تنفيذ العملية كوحدة لا تتجزأ", False),
    (r"compare-and-swap|compare-and-set", "مقارنة ثم تبديل ذرّي", False),
    (r"ABA problem", "مشكلة ABA: تتغير القيمة ثم تعود فيظن CAS أنها لم تتغير", False),
    (r"lock-free", "خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً", False),
    (r"wait-free", "خالٍ من الانتظار: كل خيط ينهي في عدد محدود من الخطوات", False),
    (r"lock striping|striped (?:locks?|counters?)", "تقسيم القفل/العداد إلى شرائح لتقليل التنافس", False),
    (r"contention", "تنافس الخيوط على المورد نفسه", False),
    (r"false sharing", "مشاركة زائفة: متغيرات مستقلة في سطر الذاكرة المؤقتة نفسه", False),
    (r"cache lines?", "سطر ذاكرة التخزين المؤقت للمعالج، عادة 64 بايت", False),
    (r"torn (?:reads?|writes?|quotes?)", "قراءة ممزقة: قيمة نصف محدثة", False),
    (r"spurious wake-?ups?", "استيقاظ زائف دون إشعار", False),
    (r"busy-wait(?:ing)?|spin-wait(?:ing)?", "انتظار نشط يستهلك المعالج", False),
    (r"reentran(?:t|cy)", "قابل لإعادة الدخول: يمكن للخيط نفسه أخذ القفل مرة أخرى", False),
    (r"work[- ]stealing", "سرقة المهام: الخيط الفارغ يأخذ مهام غيره", False),
    (r"linearizab(?:le|ility)", "قابلية الخطية: كل عملية تبدو فورية بترتيب عام واحد", False),
    (r"virtual threads?", "خيوط افتراضية خفيفة تديرها JVM", False),
    (r"carrier threads?", "الخيط الحامل الذي يشغّل الخيط الافتراضي", False),
    (r"pinning|pinned (?:carrier|virtual|threads?)", "تثبيت الخيط الافتراضي على خيطه الحامل فلا يُحرَّر", False),
    (r"structured concurrency", "تزامن مُهيكل: المهام الفرعية تعيش داخل نطاق أبيها", False),
    (r"backpressure", "ضغط عكسي: إبطاء المنتج عندما يتأخر المستهلك", False),
    (r"bulkheads?", "عزل الموارد كحواجز السفينة لمنع انتشار العطل", False),
    (r"circuit breakers?", "قاطع الدائرة: يوقف الاستدعاءات مؤقتاً لخدمة متعطلة", False),
    (r"hedged requests?|request hedging|hedging (?:requests?|calls?)", "طلب احتياطي موازٍ لتقليل زمن الاستجابة البطيء", False),
    (r"jitter", "عشوائية في التأخير لمنع تزامن المحاولات", False),
    (r"exponential backoff", "تأخير أُسّي متزايد بين المحاولات", False),
    (r"thundering herd", "اندفاع جماعي: طلبات كثيرة في اللحظة نفسها", False),
    (r"(?:cache )?stampede", "تدافع: طلبات كثيرة تعيد حساب القيمة نفسها معاً", False),
    (r"single-flight", "طلب واحد مشترك لكل مفتاح بدلاً من طلبات مكررة", False),
    (r"fan-out", "توزيع العمل على عدة مهام بالتوازي", False),
    (r"fan-in", "تجميع نتائج عدة مهام", False),
    (r"tail latency", "زمن استجابة الشريحة الأبطأ مثل p99", False),
    (r"load shedding", "رفض الحمل الزائد لحماية النظام", False),
    (r"poison pill", "رسالة إيقاف خاصة تُنهي المستهلك", False),
    (r"head-of-line blocking", "حجب رأس الطابور: عنصر بطيء يؤخر ما خلفه", False),
    # ---- distributed systems -----------------------------------------------------------------------------------
    (r"idempotency keys?", "مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة", False),
    (r"idempoten(?:t|ce|cy)", "عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة", False),
    (r"exactly-once", "مرة واحدة بالضبط", False),
    (r"at-least-once", "مرة واحدة على الأقل، وقد يتكرر", False),
    (r"at-most-once", "مرة واحدة على الأكثر، وقد يضيع", False),
    (r"(?:transactional )?outbox(?: pattern)?", "صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل", False),
    (r"sagas?", "سلسلة معاملات محلية مع خطوات تعويض عند الفشل", False),
    (r"compensating (?:transactions?|actions?|steps?)|compensation", "إجراء تعويضي يعكس أثر خطوة سابقة", False),
    (r"eventual(?:ly)? consisten(?:t|cy)", "اتساق نهائي: تتطابق النسخ بعد مدة", False),
    (r"two-phase commit|2PC", "التثبيت على مرحلتين عبر عدة أنظمة", False),
    (r"quorum", "نصاب: الحد الأدنى من الموافقات المطلوبة", False),
    (r"optimistic (?:locking|concurrency)", "قفل متفائل: التحقق من رقم الإصدار عند الحفظ", False),
    (r"pessimistic locking", "قفل متشائم: قفل السجل قبل تعديله", False),
    (r"fencing tokens?", "رمز تسييج متزايد يرفض الكاتب القديم", False),
    (r"dead[- ]letter (?:queues?|topics?)", "طابور الرسائل الميتة التي فشلت معالجتها", False),
    (r"event sourcing", "تخزين الأحداث نفسها كمصدر للحقيقة", False),
    (r"read models?", "نموذج قراءة مشتق من البيانات الأصلية", False),
    (r"consistent hashing", "التجزئة المتسقة: إضافة عقدة تنقل جزءاً صغيراً من المفاتيح", False),
    (r"sharding", "تقسيم البيانات على عدة خوادم", False),
    (r"ambiguous outcomes?", "نتيجة غامضة: لا نعرف هل نُفذت العملية أم لا", False),
    (r"correlation ids?", "معرّف ترابط لتتبع الطلب عبر الخدمات", False),
    (r"graceful degradation", "تدهور تدريجي مقبول بدلاً من الانهيار", False),
    (r"token bucket", "دلو الرموز: رصيد يُعاد ملؤه بمعدل ثابت", False),
    (r"sliding[- ]window", "نافذة منزلقة تتحرك مع الزمن", False),
    (r"fixed[- ]window", "نافذة زمنية ثابتة تبدأ من جديد كل فترة", False),
    (r"rate limit(?:er|ing)", "تحديد المعدل: حد لعدد الطلبات في فترة", False),
    (r"load balanc(?:er|ing)", "موازنة الحمل بين عدة خوادم", False),
    (r"round[- ]robin", "الدور الدائري: كل خادم بدوره", False),
    # ---- finance & payments ------------------------------------------------------------------------------------
    (r"double-entry", "القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه", False),
    (r"ledgers?", "دفتر الأستاذ: السجل المحاسبي للقيود", False),
    (r"reconciliation", "المطابقة: مقارنة سجلاتنا بكشف البنك", False),
    (r"settlement", "التسوية: التحويل الفعلي للأموال بين الأطراف", False),
    (r"(?:multilateral )?netting", "المقاصّة: حساب صافي المبالغ بين الأطراف", False),
    (r"clearing(?= (?:and settlement|house|system))", "المقاصّة قبل التسوية", False),
    (r"back-valu(?:ed|ation)", "قيد بتاريخ قيمة سابق يغيّر الأرصدة اللاحقة", False),
    (r"value dates?", "تاريخ القيمة: متى يُحتسب أثر القيد", False),
    (r"(?:interest )?accrual", "استحقاق الفائدة تدريجياً", False),
    (r"minor units?", "أصغر وحدة للعملة مثل السنت", False),
    (r"basis points?|\bbps\b", "نقطة أساس = 0.01٪", False),
    (r"(?:FX |bid-ask )spreads?", "الفارق بين سعر الشراء وسعر البيع", False),
    (r"chargebacks?", "استرداد يفرضه بنك حامل البطاقة", False),
    (r"reversals?", "عكس القيد بقيد مقابل بدلاً من حذفه", False),
    (r"\bKYC\b", "اعرف عميلك: التحقق من هوية العميل", True),
    (r"\bAML\b", "مكافحة غسل الأموال", True),
    (r"sanctions (?:screening|lists?|checks?)", "فحص قوائم العقوبات الدولية", False),
    (r"structuring", "تجزئة الإيداعات للتهرب من حد الإبلاغ", False),
    (r"\bPCI(?:[- ]DSS)?\b", "معيار أمان بيانات بطاقات الدفع", True),
    (r"\bPANs?\b", "رقم البطاقة الأساسي", True),
    (r"tokeni[sz]ation", "استبدال البيانات الحساسة برمز بديل", False),
    (r"maker-checker|four-eyes", "مُنشئ ومُراجع: موافقة شخصين مختلفين", False),
    (r"separation of duties", "فصل المهام بين الأشخاص", False),
    (r"(?:direct[- ]debit|SEPA) mandates?", "تفويض الخصم المباشر", False),
    (r"overdraft", "سحب على المكشوف: رصيد سالب مسموح", False),
    (r"suspense accounts?", "حساب معلّق للمبالغ غير المطابقة مؤقتاً", False),
    (r"order books?", "دفتر الأوامر: أوامر البيع والشراء مرتبة بالسعر", False),
    (r"\bIBANs?\b", "رقم الحساب المصرفي الدولي", True),
    (r"\bBICs?\b", "رمز تعريف البنك، رمز SWIFT", True),
    (r"\bSEPA\b", "منطقة المدفوعات الموحدة باليورو", True),
    (r"banker'?s rounding|HALF_EVEN", "تقريب المصرفيين: التعادل يذهب للرقم الزوجي", False),
    (r"audit trail", "سجل تدقيق لا يُعدَّل", False),
    (r"velocity (?:checks?|rules?|counters?)", "فحص سرعة تكرار المعاملات", False),
    (r"payment rails?", "شبكة الدفع مثل البطاقات أو التحويلات", False),
    # ---- Java language & JVM -----------------------------------------------------------------------------------
    (r"type erasure|erasure", "محو الأنواع: معاملات النوع تختفي وقت التشغيل", False),
    (r"heap pollution", "تلوث الكومة: متغير عام يشير إلى نوع خاطئ", False),
    (r"\bPECS\b", "المنتج extends والمستهلك super", True),
    (r"covarian(?:t|ce)", "تغاير: النوع يتبع اتجاه الوراثة", False),
    (r"contravarian(?:t|ce)", "تغاير عكسي: النوع يعاكس اتجاه الوراثة", False),
    (r"reifiable", "نوع تبقى معلوماته كاملة وقت التشغيل", False),
    (r"phantom types?", "نوع شبحي: للتمييز وقت الترجمة فقط", False),
    (r"escape analysis", "تحليل الهروب: إزالة التخصيص إن لم يخرج الكائن من الدالة", False),
    (r"inlining", "تضمين: نسخ جسم الدالة مكان استدعائها", False),
    (r"deoptimi[sz]ation", "إلغاء التحسين والعودة للتفسير", False),
    (r"dead[- ]code elimination", "حذف الشيفرة التي لا تؤثر في النتيجة", False),
    (r"warm-?up", "الإحماء: تشغيل أولي حتى يُحسِّن JIT الشيفرة", False),
    (r"safepoints?", "نقطة آمنة تتوقف عندها الخيوط لعمل JVM", False),
    (r"stop-the-world", "إيقاف كامل لخيوط التطبيق", False),
    (r"allocation rate", "معدل تخصيص الذاكرة", False),
    (r"GC pressure", "ضغط على جامع القمامة بسبب كثرة التخصيص", False),
    (r"(?:auto)?boxing|unboxing", "تغليف القيم الأولية في كائنات وفكها", False),
    (r"string interning|interning", "توحيد النصوص المتطابقة في مخزن مشترك", False),
    (r"class ?loaders?", "محمّل الأصناف", False),
    (r"invariants?", "ثابت يجب أن يبقى صحيحاً دائماً", False),
    (r"defensive cop(?:y|ies|ying)", "نسخة دفاعية تمنع التعديل من الخارج", False),
    (r"Liskov(?: substitution)?", "مبدأ ليسكوف: النوع الفرعي يعمل حيث يُتوقع الأب", False),
    (r"dependency inversion", "عكس الاعتماديات: الاعتماد على التجريدات", False),
    (r"open/closed principle|open-closed principle", "مفتوح للتوسعة، مغلق للتعديل", False),
    (r"hexagonal architecture|ports and adapters", "المعمارية السداسية: منافذ ومحوّلات", False),
    (r"aggregate roots?|DDD aggregates?|aggregate invariants?", "تجميع: مجموعة كائنات تحمي ثوابتها كوحدة", False),
    (r"bounded contexts?", "سياق محدود له نموذجه ولغته الخاصة", False),
    (r"value objects?", "كائن قيمة: يُعرَّف بقيمته لا بهويته", False),
    (r"domain events?", "حدث مجال: شيء مهم حدث في العمل", False),
    (r"exhaustive(?:ness)?", "شمولية: تغطية كل الحالات الممكنة", False),
    (r"sealed (?:hierarch(?:y|ies)|interfaces?|types?)", "تسلسل مختوم: الأنواع الفرعية محددة مسبقاً", False),
    (r"record patterns?", "نمط السجل: فحص النوع وتفكيك الحقول معاً", False),
    (r"serialization prox(?:y|ies)", "وكيل التسلسل: كائن بسيط يُسلسَل بدلاً من الأصلي", False),
    (r"gadget chains?", "سلسلة أدوات تُستغل عند إلغاء التسلسل لتنفيذ شيفرة", False),
    (r"deseriali[sz]ation", "إلغاء التسلسل: إعادة بناء الكائن من البايتات", False),
    (r"monotonic deque", "طابور ثنائي رتيب", False),
    (r"monotonic(?: clock)?", "رتيب: لا يرجع للخلف", False),
    (r"memoi[sz](?:ation|er|e)", "حفظ نتيجة الحساب لإعادة استخدامها", False),
    (r"amorti[sz]ed", "متوسط التكلفة على المدى الطويل", False),
    (r"red-black trees?", "شجرة حمراء-سوداء متوازنة", False),
    (r"treeif(?:y|ied|ication)", "تحويل سلسلة الدلو إلى شجرة", False),
    (r"load factor", "معامل التحميل: نسبة الامتلاء قبل التوسيع", False),
    (r"k-way merge", "دمج K قوائم مرتبة", False),
    (r"fail-fast", "فشل سريع: الإبلاغ عن الخطأ فوراً", False),
    (r"short-circuit(?:ing|s)?", "إيقاف مبكر عند معرفة النتيجة", False),
    (r"lazy evaluation|lazily evaluated", "تقييم كسول: الحساب عند الحاجة فقط", False),
    (r"side[- ]effect(?:s|-free)?", "أثر جانبي: تغيير حالة خارج الدالة", False),
    (r"suppressed exceptions?", "استثناء مكبوت مرفق بالاستثناء الأساسي", False),
    (r"checked exceptions?", "استثناء يُلزم المترجم بمعالجته", False),
    (r"redaction|redact(?:ed|ing)?", "حجب البيانات الحساسة", False),
    (r"copy-on-write", "النسخ عند الكتابة", False),
    (r"snapshots?", "لقطة متسقة للحالة في لحظة واحدة", False),
    (r"\bJIT\b", "المترجم الفوري أثناء التشغيل", True),
    (r"non-deterministic(?:ally)?|nondeterministic(?:ally)?", "غير حتمي: قد تختلف النتيجة أو الترتيب بين التشغيلات", False),
    (r"deterministic(?:ally)?", "حتمي: النتيجة والترتيب نفسهما في كل تشغيل", False),
    # ---- medium difficulty: engineering ------------------------------------------------------------------------
    (r"thread[- ]safe(?:ty)?", "آمن عند الاستخدام من عدة خيوط معاً", False),
    (r"immutab(?:le|ility)", "غير قابل للتغيير بعد الإنشاء", False),
    (r"mutable", "قابل للتغيير بعد الإنشاء", False),
    (r"mutual exclusion", "استبعاد متبادل: خيط واحد فقط في كل مرة", False),
    (r"critical sections?", "المقطع الحرج الذي يحميه القفل", False),
    (r"monitor locks?", "قفل المراقب المرتبط بكل كائن", False),
    (r"throughput", "الإنتاجية: عدد العمليات في وحدة الزمن", False),
    (r"latency", "زمن الاستجابة", False),
    (r"scalab(?:le|ility)", "قابلية التوسع مع زيادة الحمل", False),
    (r"bottlenecks?", "عنق الزجاجة الذي يحد الأداء", False),
    (r"resilien(?:ce|t)", "المرونة والتعافي من الأعطال", False),
    (r"fault[- ]toleran(?:t|ce)", "تحمّل الأعطال دون توقف الخدمة", False),
    (r"outages?", "انقطاع الخدمة", False),
    (r"downstream", "الخدمة التالية التي نستدعيها", False),
    (r"upstream", "الخدمة السابقة التي تستدعينا أو ترسل إلينا", False),
    (r"payloads?", "حمولة الطلب: البيانات المرسلة", False),
    (r"trade-?offs?", "مفاضلة بين مزايا وعيوب", False),
    (r"edge cases?", "حالة حدّية نادرة", False),
    (r"boilerplate", "شيفرة متكررة لا تضيف منطقاً", False),
    (r"preconditions?", "شرط مسبق يجب تحققه قبل التنفيذ", False),
    (r"postconditions?", "شرط مضمون بعد التنفيذ", False),
    (r"encapsulation", "التغليف: إخفاء الحالة الداخلية خلف الدوال", False),
    (r"polymorphism", "تعدد الأشكال: الاستدعاء نفسه بسلوك مختلف حسب النوع", False),
    (r"abstraction", "التجريد: إظهار الأساسي وإخفاء التفاصيل", False),
    (r"inheritance", "الوراثة من صنف أب", False),
    (r"composition", "التركيب: بناء الكائن من كائنات أخرى", False),
    (r"dependency injection", "حقن الاعتماديات من الخارج بدل إنشائها داخلياً", False),
    (r"single responsibility", "مسؤولية واحدة لكل صنف", False),
    (r"interface segregation", "فصل الواجهات الكبيرة إلى واجهات صغيرة", False),
    (r"aliasing", "تعدد المراجع إلى الكائن نفسه", False),
    (r"memory leaks?", "تسرب الذاكرة: كائنات لا تُحرَّر", False),
    (r"garbage collect(?:ion|or|ed)", "جمع القمامة: تحرير الذاكرة تلقائياً", False),
    (r"overflow", "تجاوز السعة الرقمية", False),
    (r"precision", "الدقة: عدد الأرقام المعنوية", False),
    (r"rounding modes?", "طريقة التقريب", False),
    (r"serialization", "التسلسل: تحويل الكائن إلى بايتات", False),
    (r"reflection", "الانعكاس: فحص الأصناف واستدعاؤها وقت التشغيل", False),
    (r"cancellation", "الإلغاء", False),
    (r"context propagation|propagat(?:e|es|ed|ion)", "تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط", False),
    (r"exception translation", "تحويل الاستثناء إلى استثناء الطبقة الأعلى", False),
    (r"unchecked exceptions?", "استثناء لا يُلزم المترجم بمعالجته", False),
    (r"thread pools?", "مجموعة خيوط يُعاد استخدامها", False),
    (r"producer[- ]consumer", "نمط المنتج والمستهلك عبر طابور", False),
    (r"intermediate operations?", "عملية وسيطة كسولة في Stream", False),
    (r"terminal operations?", "عملية طرفية تشغّل الـStream", False),
    (r"eager(?:ly)?", "فوري: يُحسب مباشرة لا عند الحاجة", False),
    (r"throttl(?:e|es|ed|ing)", "إبطاء أو تقييد معدل الطلبات", False),
    (r"batching", "التجميع في دفعات", False),
    (r"pagination", "تقسيم النتائج إلى صفحات", False),
    (r"cursors?", "مؤشر يحدد موضع الصفحة التالية", False),
    (r"(?:hash )?collisions?", "تصادم: مفتاحان في الخانة نفسها", False),
    (r"buckets?", "خانة في جدول التجزئة", False),
    (r"concurrent modification", "تعديل المجموعة أثناء التكرار عليها", False),
    (r"fallbacks?", "بديل احتياطي عند الفشل", False),
    (r"timeouts?", "مهلة زمنية قصوى", False),
    (r"deadlines?", "موعد نهائي مطلق لإنهاء العملية", False),
    (r"retr(?:y|ies|ied|ying)", "إعادة المحاولة", False),
    (r"contracts?", "عقد: ما تضمنه الدالة للمستدعي", False),
    (r"schemas?", "مخطط البيانات", False),
    (r"checksums?", "مجموع اختباري للتحقق من سلامة البيانات", False),
    (r"hashing", "التجزئة: تحويل المفتاح إلى رقم", False),
    (r"generics", "الأنواع العامة", False),
    (r"wildcards?", "حرف البدل ? في الأنواع العامة", False),
    (r"heap", "الكومة", False),
    # ---- medium difficulty: finance -----------------------------------------------------------------------------
    (r"compliance", "الامتثال للأنظمة واللوائح", False),
    (r"regulators?", "الجهة الرقابية", False),
    (r"fraud", "الاحتيال", False),
    (r"merchants?", "التاجر", False),
    (r"invoices?", "فاتورة", False),
    (r"refunds?", "استرداد المبلغ للعميل", False),
    (r"(?:bank|account) statements?|statement lines?", "كشف الحساب", False),
    (r"interest rates?", "سعر الفائدة", False),
    (r"(?:exchange|FX) rates?", "سعر صرف العملة", False),
    (r"currency pairs?", "زوج عملات مثل EUR/USD", False),
    (r"(?:FX|price) quotes?", "عرض سعر صالح لفترة محددة", False),
    (r"thresholds?", "حد يُطلق إجراءً عند تجاوزه", False),
    (r"payouts?", "صرف مبلغ إلى المستفيد", False),
    (r"top-?ups?", "شحن الرصيد", False),
    (r"audit(?:ors?|ing|s)?", "التدقيق", False),
    (r"billing", "الفوترة", False),
    (r"debits?", "قيد خصم من الحساب", False),
]

_COMPILED = [(re.compile(r"(?<![\w\-/.])(" + pat + r")(?![\w\-])", 0 if cs else re.IGNORECASE), gloss)
             for pat, gloss, cs in GLOSSARY]
ARABIC = re.compile(r"[\u0600-\u06FF]")


def _protect_spans(text, patterns):
    """Return a list of (start, end) spans that must not be touched."""
    spans = []
    for p in patterns:
        for m in p.finditer(text):
            spans.append((m.start(), m.end()))
    return spans


def _gloss_segments(text, segments, already):
    """Insert glosses into text, only inside the allowed (start, end) segments. Returns new text."""
    inserts = []  # (position, string)
    used = set()
    # spans already glossed (avoid overlaps like 'idempotency key' / 'idempotency'), including glosses from a
    # previous run: any term immediately followed by " (<Arabic>" is protected.
    taken = []
    for rx, _ in _COMPILED:
        for m in rx.finditer(text):
            if text[m.end(1):m.end(1) + 2] == " (" and ARABIC.match(text, m.end(1) + 2):
                taken.append((m.start(1), m.end(1)))
    for m in re.finditer(r"\([\u0600-\u06FF][^)]*\)", text):     # never gloss inside an Arabic gloss
        taken.append((m.start(), m.end()))
    for rx, gloss in _COMPILED:
        if gloss in already or gloss in used:
            continue
        for seg_start, seg_end, protected in segments:
            hit = None
            for m in rx.finditer(text, seg_start, seg_end):
                s, e = m.start(1), m.end(1)
                if any(a <= s < b or a < e <= b for a, b in protected) or any(a <= s < b or a < e <= b for a, b in taken):
                    continue
                if text[e:e + 1] == "/":
                    continue                   # e.g. "PCI/GDPR": gloss a cleaner occurrence instead
                after = text[e:e + 3]
                if after.startswith(" (") and ARABIC.search(text[e:e + 6] or ""):
                    hit = "skip"
                    break
                hit = (s, e)
                break
            if hit == "skip":
                used.add(gloss)
                break
            if hit:
                inserts.append((hit[1], f" ({gloss})"))
                taken.append(hit)
                used.add(gloss)
                break
    for pos, s in sorted(inserts, reverse=True):
        text = text[:pos] + s + text[pos:]
    return text, len(inserts)


JAVA_COMMENT = re.compile(r"/\*.*?\*/|//[^\n]*", re.S)
JAVA_STRING = re.compile(r'"""(?:.|\n)*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\])\'')
JAVA_PROTECT = [re.compile(r"\{@(?:code|link|linkplain|literal|value)\b(?:[^{}]|\{[^{}]*\})*\}"),
                re.compile(r"<pre>.*?</pre>", re.S), re.compile(r"<[^>\n]+>"),
                re.compile(r"@(?:see|param|throws|exception)\s+\S+"), re.compile(r"https?://\S+")]


def gloss_java(src):
    # comments that are not inside string literals
    strings = [(m.start(), m.end()) for m in JAVA_STRING.finditer(src)]
    segments = []
    for m in JAVA_COMMENT.finditer(src):
        if any(a <= m.start() < b for a, b in strings):
            continue
        body = src[m.start():m.end()]
        prot = [(m.start() + a, m.start() + b) for a, b in _protect_spans(body, JAVA_PROTECT)]
        segments.append((m.start(), m.end(), prot))
    return _gloss_segments(src, segments, src)


MD_PROTECT = [re.compile(r"`[^`\n]*`"), re.compile(r"\]\([^)]*\)"), re.compile(r"https?://\S+"),
              re.compile(r"<[^>\n]+>"), re.compile(r"\[[^\]]*\]\[[^\]]*\]")]


def gloss_markdown(src):
    segments, pos, fence = [], 0, None
    for line in src.split("\n"):
        start, end = pos, pos + len(line)
        stripped = line.lstrip()
        if fence:
            if stripped.startswith(fence):
                fence = None
        elif stripped.startswith("```") or stripped.startswith("~~~"):
            fence = stripped[:3]
        elif not stripped.startswith("#") and not stripped.startswith("<!--") and stripped:
            prot = [(start + a, start + b) for a, b in _protect_spans(line, MD_PROTECT)]
            segments.append((start, end, prot))
        pos = end + 1
    return _gloss_segments(src, segments, src)


SKIP_DIRS = {"target", ".git", ".idea", "node_modules"}


def repo_files(root):
    for d, dirs, fs in os.walk(root):
        dirs[:] = [x for x in dirs if x not in SKIP_DIRS]
        for f in fs:
            if f.endswith(".java") or f.endswith(".md"):
                yield os.path.join(d, f)


def process(path, write=True):
    src = open(path, encoding="utf-8").read()
    new, n = (gloss_java if path.endswith(".java") else gloss_markdown)(src)
    if n and write:
        open(path, "w", encoding="utf-8").write(new)
    return n


def main(argv):
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    cmd = argv[1] if len(argv) > 1 else "apply"
    files = argv[2:] or list(repo_files(root))
    total, changed = 0, []
    for f in files:
        n = process(f, write=(cmd == "apply"))
        if n:
            total += n
            changed.append((f, n))
    if cmd == "check":
        for f, n in changed:
            print(f"{os.path.relpath(f, root)}: {n} gloss(es) missing")
        return 1 if changed else 0
    print(f"added {total} gloss(es) in {len(changed)} file(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
