package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId

/**
 * Static, localized phrase catalogue, keyed by CueId and Sarvam language code.
 * Sarvam Bulbul only renders these strings; it never grades form or generates coaching text.
 */
object CueCatalog {
    const val MAX_WORDS = 10

    private val EN_IN = mapOf(
        CueId.CORRECT to "Correct. Push through your heels.",
        CueId.WRONG_DEPTH to "Depth short. Bend your knees lower.",
        CueId.WRONG_FORWARD_LEAN to "Leaning forward. Keep your chest tall.",
        CueId.WRONG_KNEE_DRIFT to "Knees inward. Drive them out.",
        CueId.WRONG_TEMPO to "Too fast. Slow the descent.",
        CueId.WRONG_CAMERA to "Reposition. Use a side view.",
        CueId.NO_PERSON to "No person detected. Face the camera.",
    )

    private val HI_IN = mapOf(
        CueId.CORRECT to "सही। एड़ियों से दबाएँ।",
        CueId.WRONG_DEPTH to "गहराई कम। घुटने और नीचे झुकाएँ।",
        CueId.WRONG_FORWARD_LEAN to "आगे झुक रहे हैं। छाती सीधी रखें।",
        CueId.WRONG_KNEE_DRIFT to "घुटने अंदर। बाहर धकेलें।",
        CueId.WRONG_TEMPO to "बहुत तेज़। नीचे धीरे जाएँ।",
        CueId.WRONG_CAMERA to "कैमरा सेट करें। साइड से दिखें।",
        CueId.NO_PERSON to "व्यक्ति दिखा नहीं। कैमरे के सामने आएँ।",
    )

    // Placeholder localized short cues for remaining Sarvam languages (refinable).
    private val BN_IN = mapOf(
        CueId.CORRECT to "ঠিক আছে। পা দিয়ে চাপ দিন।",
        CueId.WRONG_DEPTH to "গভীরতা কম। আর নিচে নামুন।",
        CueId.WRONG_FORWARD_LEAN to "সামনে ঝুঁকছেন। বুক সোজা রাখুন।",
        CueId.WRONG_KNEE_DRIFT to "হাঁটু ভেতরে। বাইরে ঠেলুন।",
        CueId.WRONG_TEMPO to "খুব দ্রুত। ধীরে নামুন।",
        CueId.WRONG_CAMERA to "ক্যামেরা সামনে রাখুন। পাশ থেকে দেখুন।",
        CueId.NO_PERSON to "কেউ দেখা যাচ্ছে না। ক্যামেরার সামনে আসুন।",
    )

    private val GU_IN = mapOf(
        CueId.CORRECT to "બરાબર. હીલથી દબાણ આપો.",
        CueId.WRONG_DEPTH to "ઊંડાઈ ઓછી. ઘૂંટણ વધુ વાળો.",
        CueId.WRONG_FORWARD_LEAN to "આગળ ઝુક્યા છો. છાતી સીધી રાખો.",
        CueId.WRONG_KNEE_DRIFT to "ઘૂંટણ અંદર. બહાર ધકેલો.",
        CueId.WRONG_TEMPO to "ખૂબ ઝડપી. ધીમે નીચે જાઓ.",
        CueId.WRONG_CAMERA to "કેમેરા ગોઠવો. બાજુથી દેખાઓ.",
        CueId.NO_PERSON to "કોઈ દેખાતું નથી. કેમેરા સામે આવો.",
    )

    private val KN_IN = mapOf(
        CueId.CORRECT to "ಸರಿ. ಹಿಮ್ಮಡಿಯಿಂದ ಒತ್ತಿರಿ.",
        CueId.WRONG_DEPTH to "ಆಳ ಕಡಿಮೆ. ಮಂಡಿಯನ್ನು ಇನ್ನು ಬಗ್ಗಿಸಿರಿ.",
        CueId.WRONG_FORWARD_LEAN to "ಮುಂದಕ್ಕೆ ಬಾಗಿದ್ದೀರಿ. ಎದೆ ನೇರವಾಗಿಡಿ.",
        CueId.WRONG_KNEE_DRIFT to "ಮಂಡಿ ಒಳಗೆ. ಹೊರಗೆ ತಳ್ಳಿರಿ.",
        CueId.WRONG_TEMPO to "ತುಂಬಾ ವೇಗ. ನಿಧಾನವಾಗಿ ಇಳಿಯಿರಿ.",
        CueId.WRONG_CAMERA to "ಕ್ಯಾಮೆರಾ ಸರಿಪಡಿಸಿ. ಪಕ್ಕದಿಂದ ತೋರಿರಿ.",
        CueId.NO_PERSON to "ಯಾರೂ ಕಾಣಿಸುತ್ತಿಲ್ಲ. ಕ್ಯಾಮೆರಾ ಎದುರು ನಿಲ್ಲಿರಿ.",
    )

    private val ML_IN = mapOf(
        CueId.CORRECT to "ശരി. കുതികാൽ അമർത്തുക.",
        CueId.WRONG_DEPTH to "ആഴം കുറവ്. കാൽമുട്ട് കൂടുതൽ വളയ്ക്കുക.",
        CueId.WRONG_FORWARD_LEAN to "മുന്നോട്ട് ചാഞ്ഞു. നെഞ്ച് നിവർന്നു വയ്ക്കുക.",
        CueId.WRONG_KNEE_DRIFT to "മുട്ട് അകത്തേക്ക്. പുറത്തേക്ക് തള്ളുക.",
        CueId.WRONG_TEMPO to "വേഗം കൂടുതൽ. പതുക്കെ ഇറങ്ങുക.",
        CueId.WRONG_CAMERA to "ക്യാമറ ക്രമീകരിക്കുക. വശത്ത് നിന്ന് കാണിക്കുക.",
        CueId.NO_PERSON to "ആരും കാണിസുന്നില്ല. ക്യാമറയ്ക്ക് മുന്നിൽ നിൽക്കുക.",
    )

    private val MR_IN = mapOf(
        CueId.CORRECT to "बरोबर. टाचांनी दाबा.",
        CueId.WRONG_DEPTH to "खोली कमी. गुडघे अधिक वाकवा.",
        CueId.WRONG_FORWARD_LEAN to "पुढे झुकला आहात. छाती सरळ ठेवा.",
        CueId.WRONG_KNEE_DRIFT to "गुडघे आत. बाहेर ढकला.",
        CueId.WRONG_TEMPO to "खूप वेगवान. हळूहळू खाली जा.",
        CueId.WRONG_CAMERA to "कॅमेरा सेट करा. बाजूने दिसा.",
        CueId.NO_PERSON to "कोणी दिसत नाही. कॅमेरासमोर या.",
    )

    private val OD_IN = mapOf(
        CueId.CORRECT to "ଠିକ୍ ଅଛି। ଗୋଇଠିରେ ଚାପ ଦିଅନ୍ତୁ।",
        CueId.WRONG_DEPTH to "ଗଭୀରତା କମ୍। ଆଣ୍ଠୁ ଅଧିକ ନୁଆଁନ୍ତୁ।",
        CueId.WRONG_FORWARD_LEAN to "ଆଗକୁ ନୁଆଁୁଛନ୍ତି। ଛାତି ସିଧା ରଖନ୍ତୁ।",
        CueId.WRONG_KNEE_DRIFT to "ଆଣ୍ଠୁ ଭିତରକୁ। ବାହାରକୁ ଠେଲନ୍ତୁ।",
        CueId.WRONG_TEMPO to "ବହୁତ ଦ୍ରୁତ। ଧୀରେ ତଳକୁ ଯାଆନ୍ତୁ।",
        CueId.WRONG_CAMERA to "କ୍ୟାମେରା ଠିକ୍ କରନ୍ତୁ। ପାଖରୁ ଦେଖାନ୍ତୁ।",
        CueId.NO_PERSON to "କେହି ଦିଶୁନାହାଁନ୍ତି। କ୍ୟାମେରା ସାମ୍ନାକୁ ଆସନ୍ତୁ।",
    )

    private val PA_IN = mapOf(
        CueId.CORRECT to "ਠੀਕ ਹੈ। ਅੱਡੀਆਂ ਨਾਲ ਦਬਾਓ।",
        CueId.WRONG_DEPTH to "ਡੂੰਘਾਈ ਘੱਟ। ਗੋਡੇ ਹੋਰ ਮੋੜੋ।",
        CueId.WRONG_FORWARD_LEAN to "ਅੱਗੇ ਝੁਕ ਰਹੇ ਹੋ। ਛਾਤੀ ਸਿੱਧੀ ਰੱਖੋ।",
        CueId.WRONG_KNEE_DRIFT to "ਗੋਡੇ ਅੰਦਰ। ਬਾਹਰ ਧੱਕੋ।",
        CueId.WRONG_TEMPO to "ਬਹੁਤ ਤੇਜ਼। ਹੌਲੀ ਹੌਲੀ ਥੱਲੇ ਜਾਓ।",
        CueId.WRONG_CAMERA to "ਕੈਮਰਾ ਸੈੱਟ ਕਰੋ। ਪਾਸੇ ਤੋਂ ਦਿਖੋ।",
        CueId.NO_PERSON to "ਕੋਈ ਨਜ਼ਰ ਨਹੀਂ ਆਇਆ। ਕੈਮਰੇ ਸਾਹਮਣੇ ਆਓ।",
    )

    private val TA_IN = mapOf(
        CueId.CORRECT to "சரி. குதிகால் அழுத்தவும்.",
        CueId.WRONG_DEPTH to "ஆழம் குறைவு. முழங்காலை மேலும் வளைக்கவும்.",
        CueId.WRONG_FORWARD_LEAN to "முன்னோக்கி சாய்ந்துள்ளீர்கள். மார்பை நேராக வைக்கவும்.",
        CueId.WRONG_KNEE_DRIFT to "முழங்கால் உள்ளே. வெளியே தள்ளவும்.",
        CueId.WRONG_TEMPO to "மிக வேகம். மெதுவாக இறங்கவும்.",
        CueId.WRONG_CAMERA to "கேமராவை சரிசெய்யவும். பக்கத்திலிருந்து காட்டவும்.",
        CueId.NO_PERSON to "எவரும் தெரியவில்லை. கேமரா முன் நிற்கவும்.",
    )

    private val TE_IN = mapOf(
        CueId.CORRECT to "సరైనది. మడమలతో నొక్కండి.",
        CueId.WRONG_DEPTH to "లోతు తక్కువ. మోకాలు ఇంకా వంచండి.",
        CueId.WRONG_FORWARD_LEAN to "ముందుకు వంగుతున్నారు. ఛాతీ నిటారుగా ఉంచండి.",
        CueId.WRONG_KNEE_DRIFT to "మోకాలు లోపలికి. బయటికి నెట్టండి.",
        CueId.WRONG_TEMPO to "చాలా వేగంగా. నెమ్మదిగా దిగండి.",
        CueId.WRONG_CAMERA to "కెమెరా సర్దుకోండి. పక్క నుంచి కనిపించండి.",
        CueId.NO_PERSON to "ఎవరూ కనిపించడం లేదు. కెమెరా ముందు నిలబడండి.",
    )

    val CATALOG: Map<String, Map<CueId, String>> = mapOf(
        "en-IN" to EN_IN, "hi-IN" to HI_IN, "bn-IN" to BN_IN, "gu-IN" to GU_IN,
        "kn-IN" to KN_IN, "ml-IN" to ML_IN, "mr-IN" to MR_IN, "od-IN" to OD_IN,
        "pa-IN" to PA_IN, "ta-IN" to TA_IN, "te-IN" to TE_IN,
    )
    val SUPPORTED_LANGUAGES: Set<String> get() = CATALOG.keys

    init {
        for ((language, phrases) in CATALOG) {
            require(phrases.keys == CueId.entries.toSet()) { "Missing cues for $language" }
        }
    }

    fun text(cue: CueId, language: String = "en-IN"): String =
        CATALOG[language]?.get(cue)
            ?: throw IllegalArgumentException("Unsupported language '$language'")
}
