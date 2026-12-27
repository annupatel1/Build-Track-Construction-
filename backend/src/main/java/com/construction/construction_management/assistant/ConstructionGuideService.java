package com.construction.construction_management.assistant;

import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Built-in Indian construction quick-reference estimator and FAQ helper.
 * Used transparently when a live Gemini API key is not configured or temporarily unreachable.
 */
@Service
public class ConstructionGuideService {

    private static final Locale INDIA = Locale.of("en", "IN");

    // Matches e.g. "2000 sq ft", "2,000 sq. feet", "1500sqft", "100 gaj", "120 sq m"
    private static final Pattern AREA_PATTERN = Pattern.compile(
            "(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d+)?)\\s*(sq\\.?\\s*(?:ft|feet|foot)|sqft|sft|square\\s*(?:ft|feet|foot)|वर्ग\\s*फुट|sq\\.?\\s*yd|sq\\.?\\s*yard|gaj|गज|sq\\.?\\s*m|sqm|square\\s*met(?:er|re)s?)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern FLOORS_PATTERN = Pattern.compile(
            "\\b(?:g\\s*\\+\\s*(\\d)|([2-5])\\s*(?:floors?|storeys?|stories|मंज़िल|मंजिल))\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final String DISCLAIMER_EN =
            "Rough estimate only — actual costs and quantities vary by city, soil, structural design, and material brands. Confirm final BOQ with a contractor or engineer.";
    private static final String DISCLAIMER_HI =
            "यह केवल मोटा अनुमान है — वास्तविक खर्च शहर, मिट्टी, डिज़ाइन और मटेरियल ब्रांड के हिसाब से बदलता है। अंतिम BOQ की पुष्टि ठेकेदार या इंजीनियर से करें।";

    public AssistantChatResponse answer(String rawQuestion, String language) {
        String q = rawQuestion == null ? "" : rawQuestion.trim();
        String lower = q.toLowerCase(Locale.ROOT);
        boolean hi = "hi".equalsIgnoreCase(language) || containsDevanagari(q);

        Optional<String> estimate = tryCostEstimate(q, lower, hi);
        if (estimate.isPresent()) {
            return new AssistantChatResponse(
                    estimate.get(),
                    "QUICK_GUIDE",
                    hi ? DISCLAIMER_HI : DISCLAIMER_EN);
        }

        if (containsAny(lower, "material", "cement", "steel", "sand", "aggregate", "brick", "sariya", "सीमेंट", "सरिया", "रेत", "गिट्टी", "ईंट")) {
            return new AssistantChatResponse(
                    hi ? materialGuideHi() : materialGuideEn(),
                    "QUICK_GUIDE",
                    hi ? DISCLAIMER_HI : DISCLAIMER_EN);
        }

        if (containsAny(lower, "curing", "water", "tarai", "तराई", "क्योरिंग")) {
            return new AssistantChatResponse(
                    hi ? curingGuideHi() : curingGuideEn(),
                    "QUICK_GUIDE",
                    hi ? DISCLAIMER_HI : DISCLAIMER_EN);
        }

        if (containsAny(lower, "shuttering", "formwork", "striking", "props", "deshuttering", "शटरिंग")) {
            return new AssistantChatResponse(
                    hi ? shutteringGuideHi() : shutteringGuideEn(),
                    "QUICK_GUIDE",
                    hi ? DISCLAIMER_HI : DISCLAIMER_EN);
        }

        if (containsAny(lower, "lap", "splice", "rebar", "slab thickness", "mix ratio", "m20", "m25")) {
            return new AssistantChatResponse(
                    hi ? structuralQuickRefHi() : structuralQuickRefEn(),
                    "QUICK_GUIDE",
                    hi ? DISCLAIMER_HI : DISCLAIMER_EN);
        }

        if (containsAny(lower, "buildtrack", "otp", "register", "login", "attendance", "wage", "export", "csv", "engineer", "invite", "purchase order", "how to use", "हाज़िरी", "मज़दूरी", "लॉग इन")) {
            return new AssistantChatResponse(
                    hi ? buildTrackHelpHi() : buildTrackHelpEn(),
                    "QUICK_GUIDE",
                    hi ? "BuildTrack उपयोग सहायता" : "BuildTrack quick guide");
        }

        if (containsAny(lower, "cost", "budget", "money", "price", "rate", "per sq", "expense", "kitna", "kharcha", "खर्च", "लागत", "पैसा", "कितना")) {
            return new AssistantChatResponse(
                    hi ? generalCostGuideHi() : generalCostGuideEn(),
                    "QUICK_GUIDE",
                    hi ? DISCLAIMER_HI : DISCLAIMER_EN);
        }

        if (containsAny(lower, "hi", "hello", "hey", "namaste", "नमस्ते", "help", "मदद")) {
            return new AssistantChatResponse(
                    hi ? welcomeHi() : welcomeEn(),
                    "QUICK_GUIDE",
                    hi ? "क्विक गाइड मोड" : "Quick guide mode");
        }

        return new AssistantChatResponse(
                hi ? fallbackHi() : fallbackEn(),
                "QUICK_GUIDE",
                hi ? "क्विक गाइड मोड — लाइव AI अभी चालू नहीं है" : "Quick guide mode — live AI is not enabled yet");
    }

    private Optional<String> tryCostEstimate(String original, String lower, boolean hi) {
        Matcher matcher = AREA_PATTERN.matcher(original);
        if (!matcher.find()) {
            return Optional.empty();
        }

        String numText = matcher.group(1).replace(",", "");
        String unit = matcher.group(2).toLowerCase(Locale.ROOT);
        double rawArea;
        try {
            rawArea = Double.parseDouble(numText);
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }

        double sqft = rawArea;
        String unitNote = "";
        if (unit.contains("gaj") || unit.contains("yd") || unit.contains("yard") || unit.contains("गज")) {
            sqft = rawArea * 9.0;
            unitNote = hi
                    ? String.format(INDIA, " (%.0f गज ≈ %s वर्ग फुट)", rawArea, formatNumber(sqft))
                    : String.format(INDIA, " (%.0f gaj ≈ %s sq ft)", rawArea, formatNumber(sqft));
        } else if (unit.contains("m")) {
            sqft = rawArea * 10.7639;
            unitNote = hi
                    ? String.format(INDIA, " (%.0f वर्ग मीटर ≈ %s वर्ग फुट)", rawArea, formatNumber(sqft))
                    : String.format(INDIA, " (%.0f sq m ≈ %s sq ft)", rawArea, formatNumber(sqft));
        }

        if (sqft < 50 || sqft > 500_000) {
            return Optional.of(hi
                    ? "कृपया 50 से 5,00,000 वर्ग फुट के बीच का क्षेत्रफल लिखें (जैसे: '2000 sq ft घर बनाने में कितना खर्च आएगा?')।"
                    : "Please enter a built-up area between 50 and 500,000 sq ft (for example: 'Cost to build a 2000 sq ft house').");
        }

        int floors = detectFloors(lower);
        double totalSqft = sqft;
        String floorNote = "";
        if (floors > 1) {
            totalSqft = sqft * floors;
            floorNote = hi
                    ? "\nनोट: यदि " + formatNumber(sqft) + " वर्ग फुट हर मंजिल का एरिया है, तो " + floors + " मंजिल का कुल एरिया ≈ " + formatNumber(totalSqft) + " वर्ग फुट माना गया है।"
                    : "\nNote: Assuming " + formatNumber(sqft) + " sq ft per floor × " + floors + " floors = " + formatNumber(totalSqft) + " sq ft total built-up area.";
        }

        // Typical Indian residential turnkey construction rates (INR per sq ft, excluding land & approvals)
        double basicLow = totalSqft * 1400;
        double basicHigh = totalSqft * 1700;
        double stdLow = totalSqft * 1800;
        double stdHigh = totalSqft * 2300;
        double premLow = totalSqft * 2500;
        double premHigh = totalSqft * 3500;

        long cementBags = Math.round(totalSqft * 0.42);
        double steelTonnes = Math.round((totalSqft * 4.0) / 100.0) / 10.0; // 4 kg/sqft rounded to 0.1 MT
        long sandCft = Math.round(totalSqft * 1.75);
        long aggCft = Math.round(totalSqft * 1.35);

        if (hi) {
            return Optional.of(
                    formatNumber(totalSqft) + " वर्ग फुट के निर्माण का मोटा खर्च" + unitNote + ":" + floorNote + "\n\n"
                    + "• बेसिक (साधारण फिनिश): " + formatInrRange(basicLow, basicHigh) + " (₹1,400–₹1,700/sq ft)\n"
                    + "• स्टैंडर्ड (बढ़िया क्वालिटी): " + formatInrRange(stdLow, stdHigh) + " (₹1,800–₹2,300/sq ft)\n"
                    + "• प्रीमियम (लक्ज़री फिनिश): " + formatInrRange(premLow, premHigh) + " (₹2,500–₹3,500/sq ft)\n\n"
                    + "मोटा मटेरियल अनुमान:\n"
                    + "• सीमेंट: ~" + formatNumber(cementBags) + " बोरी (50 kg)\n"
                    + "• सरिया (स्टील): ~" + steelTonnes + " टन\n"
                    + "• रेत: ~" + formatNumber(sandCft) + " cu ft\n"
                    + "• गिट्टी: ~" + formatNumber(aggCft) + " cu ft\n\n"
                    + "इसमें ज़मीन की कीमत, सरकारी अनुमति, और फर्नीचर शामिल नहीं हैं।");
        }

        return Optional.of(
                "Rough construction cost for " + formatNumber(totalSqft) + " sq ft" + unitNote + ":" + floorNote + "\n\n"
                + "• Basic finish: " + formatInrRange(basicLow, basicHigh) + " (₹1,400–₹1,700/sq ft)\n"
                + "• Standard finish: " + formatInrRange(stdLow, stdHigh) + " (₹1,800–₹2,300/sq ft)\n"
                + "• Premium finish: " + formatInrRange(premLow, premHigh) + " (₹2,500–₹3,500/sq ft)\n\n"
                + "Approx. main material quantities:\n"
                + "• Cement: ~" + formatNumber(cementBags) + " bags (50 kg)\n"
                + "• Steel (TMT): ~" + steelTonnes + " tonnes\n"
                + "• Sand: ~" + formatNumber(sandCft) + " cu ft\n"
                + "• Aggregate: ~" + formatNumber(aggCft) + " cu ft\n\n"
                + "Excludes land cost, government approvals, compound wall, and loose furniture.");
    }

    private int detectFloors(String lower) {
        Matcher m = FLOORS_PATTERN.matcher(lower);
        if (m.find()) {
            if (m.group(1) != null) {
                return Integer.parseInt(m.group(1)) + 1; // G+1 = 2 floors
            }
            if (m.group(2) != null) {
                return Integer.parseInt(m.group(2));
            }
        }
        return 1;
    }

    private String formatInrRange(double low, double high) {
        return formatInrShort(low) + " – " + formatInrShort(high);
    }

    private String formatInrShort(double amount) {
        if (amount >= 10_000_000) {
            return String.format(INDIA, "₹%.2f Cr", amount / 10_000_000.0);
        }
        if (amount >= 100_000) {
            return String.format(INDIA, "₹%.2f Lakh", amount / 100_000.0);
        }
        return "₹" + formatNumber(amount);
    }

    private String formatNumber(double value) {
        NumberFormat nf = NumberFormat.getIntegerInstance(INDIA);
        return nf.format(Math.round(value));
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsDevanagari(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') {
                return true;
            }
        }
        return false;
    }

    private String generalCostGuideEn() {
        return "Typical Indian residential construction rates (labour + material):\n\n"
                + "• Basic finish: ₹1,400 – ₹1,700 / sq ft\n"
                + "• Standard finish: ₹1,800 – ₹2,300 / sq ft\n"
                + "• Premium finish: ₹2,500 – ₹3,500+ / sq ft\n\n"
                + "Tip: Tell me your area (e.g., \"Cost for 2000 sq ft house\" or \"1500 sq ft G+1\") and I'll calculate a rough budget and material list.";
    }

    private String generalCostGuideHi() {
        return "भारत में घर निर्माण का सामान्य खर्च (लेबर + मटेरियल):\n\n"
                + "• बेसिक फिनिश: ₹1,400 – ₹1,700 / वर्ग फुट\n"
                + "• स्टैंडर्ड फिनिश: ₹1,800 – ₹2,300 / वर्ग फुट\n"
                + "• प्रीमियम फिनिश: ₹2,500 – ₹3,500+ / वर्ग फुट\n\n"
                + "टिप: अपना एरिया लिखें (जैसे: \"2000 sq ft घर का खर्च\" या \"1500 sq ft G+1\") और मैं मोटा बजट व मटेरियल बता दूँगा।";
    }

    private String materialGuideEn() {
        return "Typical rule-of-thumb quantities per 1,000 sq ft of RCC house construction:\n\n"
                + "• Cement: ~400 – 450 bags (50 kg)\n"
                + "• Steel (TMT): ~3.8 – 4.5 tonnes (3.8–4.5 kg/sq ft)\n"
                + "• Sand: ~1,600 – 1,800 cu ft\n"
                + "• Aggregate: ~1,200 – 1,400 cu ft\n\n"
                + "Send any area (like \"2000 sq ft\") for a scaled estimate.";
    }

    private String materialGuideHi() {
        return "1,000 वर्ग फुट RCC घर के लिए अनुमानित मटेरियल:\n\n"
                + "• सीमेंट: ~400 – 450 बोरी (50 kg)\n"
                + "• सरिया (TMT): ~3.8 – 4.5 टन\n"
                + "• रेत: ~1,600 – 1,800 cu ft\n"
                + "• गिट्टी: ~1,200 – 1,400 cu ft\n\n"
                + "किसी भी एरिया (जैसे \"2000 sq ft\") का हिसाब पूछ सकते हैं।";
    }

    private String curingGuideEn() {
        return "Concrete curing reference (IS 456:2000 Cl. 13.5):\n\n"
                + "• OPC cement: minimum 7 days moist curing (10 days in hot/dry weather).\n"
                + "• PPC / Slag / Fly-ash cement: minimum 10 days (14 days in hot/dry weather).\n"
                + "• Method: ponding on flat slabs, wet hessian/burlap cloth on columns and beams.\n\n"
                + "Always follow your structural engineer's site specification.";
    }

    private String curingGuideHi() {
        return "कंक्रीट की तराई / क्योरिंग (IS 456:2000 Cl. 13.5):\n\n"
                + "• OPC सीमेंट: कम से कम 7 दिन (गर्म/सूखे मौसम में 10 दिन)।\n"
                + "• PPC / स्लैग सीमेंट: कम से कम 10 दिन (गर्म/सूखे मौसम में 14 दिन)।\n"
                + "• तरीका: छत पर पानी भरकर (पॉन्डिंग) और कॉलम/बीम पर गीले बोरे लपेटकर तराई करें।";
    }

    private String shutteringGuideEn() {
        return "Minimum formwork striking periods (IS 456:2000 Cl. 11.3, normal OPC):\n\n"
                + "• Vertical sides (columns, walls, beams): 16 – 24 hours\n"
                + "• Slab soffits (props left under): 3 days\n"
                + "• Beam soffits (props left under): 7 days\n"
                + "• Slab props: 7 days (span up to 4.5 m), 14 days (over 4.5 m)\n"
                + "• Beam props: 14 days (span up to 6 m), 21 days (over 6 m)\n\n"
                + "For PPC/cold weather, keep shuttering longer and get engineer sign-off before removing props.";
    }

    private String shutteringGuideHi() {
        return "शटरिंग हटाने का न्यूनतम समय (IS 456:2000 Cl. 11.3, OPC):\n\n"
                + "• कॉलम/दीवार/बीम के साइड: 16 – 24 घंटे\n"
                + "• स्लैब का निचला हिस्सा (प्रॉप्स लगे रहें): 3 दिन\n"
                + "• बीम का निचला हिस्सा (प्रॉप्स लगे रहें): 7 दिन\n"
                + "• स्लैब प्रॉप्स: 7 दिन (4.5 m तक), 14 दिन (4.5 m से ज़्यादा)\n"
                + "• बीम प्रॉप्स: 14 दिन (6 m तक), 21 दिन (6 m से ज़्यादा)\n\n"
                + "हटाने से पहले अपने इंजीनियर की पुष्टि ज़रूर लें।";
    }

    private String structuralQuickRefEn() {
        return "Common RCC reference values (IS 456:2000):\n\n"
                + "• Nominal mix ratios: M20 ≈ 1 : 1.5 : 3 (cement : sand : aggregate); M15 ≈ 1 : 2 : 4.\n"
                + "• Rebar lap length (tension): typically 40d – 50d for Fe500D with M20/M25 (stagger laps, max 50% at one section).\n"
                + "• Typical residential slab thickness: 125 mm – 150 mm (5\"–6\").\n\n"
                + "Never guess structural sizes — always build to drawings signed by a licensed structural engineer.";
    }

    private String structuralQuickRefHi() {
        return "सामान्य RCC रेफ़रेंस (IS 456:2000):\n\n"
                + "• मिक्स रेश्यो: M20 ≈ 1 : 1.5 : 3 (सीमेंट : रेत : गिट्टी); M15 ≈ 1 : 2 : 4।\n"
                + "• सरिया लैप लेंथ (टेंशन): आम तौर पर 40d – 50d (एक जगह 50% से ज़्यादा लैप न दें)।\n"
                + "• घरेलू छत की मोटाई: आम तौर पर 5\" – 6\" (125–150 mm)।\n\n"
                + "स्ट्रक्चरल नाप हमेशा लाइसेंस प्राप्त इंजीनियर की ड्राइंग से ही रखें।";
    }

    private String buildTrackHelpEn() {
        return "Quick guide to using BuildTrack:\n\n"
                + "• Sign up: Choose your role (Owner, Contractor, Engineer, or Labour) and verify your email with the 6-digit OTP.\n"
                + "• Start a project: Owners go to Find contractors → Start project.\n"
                + "• Labour & wages: Contractors assign labour on a project, mark daily attendance (full/half/overtime), and record wage payments.\n"
                + "• Materials & POs: Manage requests, purchase orders, goods receipts, and stock under the project's Materials tab.\n"
                + "• Engineers: Invite an engineer from Find engineers; they get scoped site access without seeing financial costs.\n"
                + "• Exports: Download CSV reports from Finance, Labour, Materials, and Progress tabs.";
    }

    private String buildTrackHelpHi() {
        return "BuildTrack इस्तेमाल करने का आसान तरीका:\n\n"
                + "• रजिस्टर करें: अपनी भूमिका चुनें और ईमेल OTP से वेरिफाई करें।\n"
                + "• प्रोजेक्ट शुरू करें: मकान मालिक 'ठेकेदार खोजें' → 'प्रोजेक्ट शुरू करें' पर जाएँ।\n"
                + "• हाज़िरी और मज़दूरी: ठेकेदार प्रोजेक्ट में मज़दूर जोड़कर रोज़ की हाज़िरी और भुगतान दर्ज करें।\n"
                + "• मटेरियल: प्रोजेक्ट के 'Materials' टैब में रिक्वेस्ट, PO और स्टॉक देखें।\n"
                + "• रिपोर्ट: Finance, Labour, Materials और Progress टैब से CSV डाउनलोड करें।";
    }

    private String welcomeEn() {
        return "Hi! I'm the BuildTrack Assistant. You can ask me:\n\n"
                + "• \"How much money to build a 2000 sq ft house?\"\n"
                + "• \"Material needed for 1500 sq ft\"\n"
                + "• \"How many days to cure concrete?\"\n"
                + "• \"When can we remove shuttering?\"\n"
                + "• \"How to use BuildTrack for wages and attendance?\"";
    }

    private String welcomeHi() {
        return "नमस्ते! मैं BuildTrack Assistant हूँ। आप मुझसे पूछ सकते हैं:\n\n"
                + "• \"2000 sq ft घर बनाने में कितना खर्च आएगा?\"\n"
                + "• \"1500 sq ft के लिए कितना सीमेंट और सरिया लगेगा?\"\n"
                + "• \"छत की तराई कितने दिन करनी चाहिए?\"\n"
                + "• \"शटरिंग कब हटाएँ?\"\n"
                + "• \"BuildTrack में हाज़िरी और मज़दूरी कैसे ट्रैक करें?\"";
    }

    private String fallbackEn() {
        return "Right now I'm running in Quick Guide mode (live AI isn't enabled on this server yet), so I can help reliably with:\n\n"
                + "• Construction budget & material estimates (e.g., \"Cost for 2000 sq ft house\")\n"
                + "• Cement, steel, sand, and aggregate rules of thumb\n"
                + "• Concrete curing, shuttering removal, and mix ratios (IS 456)\n"
                + "• How to use BuildTrack (OTP, projects, labour, wages, exports)\n\n"
                + "Try asking one of those!";
    }

    private String fallbackHi() {
        return "अभी मैं क्विक गाइड मोड में हूँ (इस सर्वर पर लाइव AI अभी चालू नहीं है)। मैं इन चीज़ों में तुरंत मदद कर सकता हूँ:\n\n"
                + "• घर बनाने का खर्च और मटेरियल अनुमान (जैसे: \"2000 sq ft घर का खर्च\")\n"
                + "• सीमेंट, सरिया, रेत और गिट्टी का मोटा हिसाब\n"
                + "• कंक्रीट तराई (क्योरिंग), शटरिंग और मिक्स रेश्यो\n"
                + "• BuildTrack उपयोग (OTP, प्रोजेक्ट, मज़दूर, हाज़िरी, CSV)\n\n"
                + "इनमें से कोई भी सवाल पूछें!";
    }
}
