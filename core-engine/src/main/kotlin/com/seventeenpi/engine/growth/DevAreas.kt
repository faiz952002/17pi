package com.seventeenpi.engine.growth

/*
 * Four more Personal Development areas (Jan 2027): Self Improvement, Communication Skills, Spiritual Development,
 * Creativity & Mindset. Written for 17π. Each lesson has a short and a detailed explanation, examples, action
 * steps and a small quiz. Islamic references give the source (surah:ayah or the hadith collection and number);
 * meanings are in simple words, not a word-for-word translation.
 */

data class QuizQ(val q: String, val options: List<String>, val right: Int)
data class RichLesson(
    val key: String, val area: String, val title: String, val short: String, val detail: String,
    val examples: List<String>, val steps: List<String>, val quiz: List<QuizQ>, val reference: String = "",
)
data class Book(val title: String, val author: String, val why: String)
data class Value(val name: String, val meaning: String, val reference: String)
data class DevArea(
    val key: String, val title: String, val line: String, val interest: String,
    val tips: List<String>, val challenges: List<String>, val lessons: List<RichLesson>,
    val books: List<Book>, val videos: List<String>, val values: List<Value> = emptyList(),
)

object DevAreas {
    val self = DevArea(
        "self", "Self Improvement", "Know yourself, small daily wins, discipline", "Self Improvement",
        tips = listOf(
            "Do the hardest task first, while your energy is fresh.",
            "Improve by 1% today. Small steps add up over a year.",
            "Write down one thing you did well today.",
            "Sleep is not lost time. A rested mind learns faster.",
            "Compare yourself with who you were yesterday, not with others.",
        ),
        challenges = listOf(
            "Wake up at the same time as yesterday.",
            "Spend 20 minutes without your phone.",
            "Finish one task you have been avoiding.",
            "Write 3 strengths you have.",
            "Keep your room or desk tidy for the whole day.",
        ),
        lessons = listOf(
            RichLesson("self_aware", "Self", "Know your strengths and weaknesses",
                "Growth starts when you see yourself clearly.",
                "Self-awareness means noticing how you think, feel and act. When you know your strengths you can use them more, and when you know your weak spots you can plan around them instead of feeling ashamed.",
                listOf("A student who knows he loses focus after 40 minutes plans short breaks.", "Someone good at explaining helps friends study and learns more herself."),
                listOf("Write 3 things you are good at and 3 you want to improve.", "Ask one trusted person what they see as your strength.", "Pick one weak spot and plan one small step for this week."),
                listOf(QuizQ("What is self-awareness?", listOf("Noticing how you think, feel and act", "Thinking you are always right", "Ignoring your mistakes"), 0),
                    QuizQ("What is a good way to handle a weak spot?", listOf("Hide it", "Plan one small step to improve it", "Feel ashamed of it"), 1))),
            RichLesson("self_discipline", "Self", "Discipline without burning out",
                "Discipline is doing what matters even when you do not feel like it.",
                "Motivation comes and goes, but routines stay. Make good actions easy (keep your books ready) and bad actions hard (phone in another room). Start small so you can keep going every day.",
                listOf("Putting gym clothes out the night before.", "Studying 15 minutes daily instead of 3 hours once a week."),
                listOf("Choose one small daily action (10 minutes).", "Do it at the same time every day.", "Tick it off in your Habit Tracker."),
                listOf(QuizQ("What lasts longer than motivation?", listOf("A routine", "A mood", "A wish"), 0),
                    QuizQ("How can you make a bad habit harder?", listOf("Keep the phone next to you", "Put the phone in another room", "Think about it more"), 1))),
            RichLesson("self_failure", "Self", "Learning from mistakes",
                "A mistake is information, not a verdict on who you are.",
                "Everyone fails sometimes. What matters is what you do next: look at what happened, take the lesson, and try again with one change. Being kind to yourself helps you try again sooner.",
                listOf("After a low test score, checking which topics were weak.", "After an argument, thinking what you would say differently."),
                listOf("Write what went wrong in one sentence.", "Write one lesson from it.", "Write one change you will try next time."),
                listOf(QuizQ("What is a mistake?", listOf("Proof you are useless", "Information to learn from", "Something to hide"), 1),
                    QuizQ("After failing, what helps most?", listOf("Trying again with one change", "Giving up", "Blaming others"), 0))),
        ),
        books = listOf(
            Book("Atomic Habits", "James Clear", "How tiny daily changes build big results."),
            Book("The 7 Habits of Highly Effective People", "Stephen R. Covey", "Principles for taking charge of your life."),
            Book("Man's Search for Meaning", "Viktor E. Frankl", "Finding purpose even in hard times."),
        ),
        videos = listOf("how to build self discipline", "how to stop procrastinating", "growth mindset explained"),
    )

    val communication = DevArea(
        "communication", "Communication Skills", "Speak clearly, listen well, present with confidence", "Communication",
        tips = listOf(
            "Listen to understand, not only to reply.",
            "Say the main point first, then the details.",
            "Use the other person's name; it shows respect.",
            "Pause instead of saying 'umm'. A pause sounds confident.",
            "Ask one open question today: 'How did that happen?'",
        ),
        challenges = listOf(
            "Have a 5-minute talk without looking at your phone.",
            "Explain something you learned today to someone in 1 minute.",
            "Give someone a sincere compliment.",
            "Record yourself speaking for 1 minute and listen back.",
            "In one conversation, ask two questions before sharing your view.",
        ),
        lessons = listOf(
            RichLesson("comm_listen", "Communication", "Active listening",
                "People feel respected when they feel heard.",
                "Active listening means giving full attention, not interrupting, and checking that you understood. You can repeat their point in your own words: 'So you mean…'. This avoids fights and builds trust.",
                listOf("A friend shares a problem and you ask 'What happened next?' instead of giving advice at once.", "In class, writing down the teacher's main point in your words."),
                listOf("Put the phone away when someone talks to you.", "Let them finish before you speak.", "Repeat their main point once: 'So you mean…'"),
                listOf(QuizQ("What is active listening?", listOf("Waiting for your turn to talk", "Full attention and checking you understood", "Giving advice quickly"), 1),
                    QuizQ("Which line shows you understood?", listOf("'So you mean…'", "'Anyway, about me…'", "'Hurry up'"), 0))),
            RichLesson("comm_clear", "Communication", "Speaking clearly",
                "Clear speaking means the listener understands you the first time.",
                "Start with your main point, use simple words, and give one example. Speak a little slower than normal and look at the person. Short sentences are easier to follow than long ones.",
                listOf("'I need help with maths chapter 3, especially fractions.' instead of a long story.", "Telling a shopkeeper exactly what you need and why."),
                listOf("Before speaking, think: what is my one main point?", "Say it first, in one short sentence.", "Add one example."),
                listOf(QuizQ("What should come first?", listOf("Many details", "The main point", "An apology"), 1),
                    QuizQ("What makes speech easier to follow?", listOf("Long sentences", "Short sentences and an example", "Speaking very fast"), 1))),
            RichLesson("comm_present", "Communication", "Presenting with confidence",
                "Confidence comes from preparation and practice.",
                "Nervousness is normal; even good speakers feel it. Prepare three key points, practise out loud a few times, and breathe slowly before you start. Look at friendly faces in the audience.",
                listOf("Practising a class presentation in front of a mirror.", "Writing three key points on a small card."),
                listOf("Write your 3 key points.", "Practise out loud 3 times.", "Before starting, take 3 slow breaths."),
                listOf(QuizQ("Is feeling nervous before speaking normal?", listOf("Yes, even good speakers feel it", "No, it means you will fail", "Only for children"), 0),
                    QuizQ("What builds confidence most?", listOf("Preparation and practice", "Speaking without preparing", "Reading every word from paper"), 0))),
        ),
        books = listOf(
            Book("How to Win Friends and Influence People", "Dale Carnegie", "Classic lessons on warmth and respect in talks."),
            Book("Crucial Conversations", "Kerry Patterson and others", "Talking calmly when the stakes are high."),
            Book("Talk Like TED", "Carmine Gallo", "What makes a talk clear and memorable."),
        ),
        videos = listOf("active listening skills", "how to speak clearly and confidently", "public speaking tips for beginners"),
    )

    val spiritual = DevArea(
        "spiritual", "Spiritual Development", "Gratitude, patience, honesty and good character", "Spirituality",
        tips = listOf(
            "Begin your work with a good intention.",
            "Thank Allah for three blessings before you sleep.",
            "A smile to your brother is charity (Jami at-Tirmidhi 1956).",
            "When angry, stay quiet for a moment and take a breath.",
            "Small good deeds done regularly are beloved to Allah (Sahih al-Bukhari 6464).",
        ),
        challenges = listOf(
            "Write 3 blessings you are grateful for.",
            "Tell the truth in a moment where a small lie would be easier.",
            "Help someone without telling anyone.",
            "Spend 10 minutes in quiet reflection about your day.",
            "Stay calm once today when you would normally get angry.",
        ),
        lessons = listOf(
            RichLesson("spirit_gratitude", "Spiritual", "Gratitude (Shukr)",
                "Gratitude turns what we have into enough.",
                "Islam teaches that thankfulness brings more blessings. Gratitude is shown in the heart (noticing blessings), on the tongue (saying Alhamdulillah) and in actions (using blessings well and helping others).",
                listOf("Saying Alhamdulillah after a meal.", "Using good health to help your parents."),
                listOf("Each night, write 3 blessings.", "Say Alhamdulillah when you notice one.", "Use one blessing to help someone this week."),
                listOf(QuizQ("According to Qur'an 14:7, what does gratitude bring?", listOf("More blessings", "Nothing", "Bad luck"), 0),
                    QuizQ("Gratitude is shown in…", listOf("Heart, tongue and actions", "Words only", "Money only"), 0)),
                "Qur'an 14:7 — If you are grateful, I will surely give you more."),
            RichLesson("spirit_patience", "Spiritual", "Patience (Sabr)",
                "Patience is staying steady in hard times while still doing your best.",
                "Sabr does not mean doing nothing. It means keeping control of yourself, continuing good work, avoiding complaints that hurt others, and trusting Allah. The Qur'an tells believers to seek help through patience and prayer.",
                listOf("Continuing to study calmly after a bad result.", "Not shouting back when someone is rude."),
                listOf("When upset, pause and breathe before reacting.", "Make dua and then take one practical step.", "Remember that hard times pass."),
                listOf(QuizQ("Does patience mean doing nothing?", listOf("Yes", "No, it means staying steady and doing your best", "Only sometimes"), 1),
                    QuizQ("Qur'an 2:153 says to seek help through…", listOf("Patience and prayer", "Anger", "Complaining"), 0)),
                "Qur'an 2:153 — Seek help through patience and prayer; Allah is with the patient."),
            RichLesson("spirit_character", "Spiritual", "Honesty and good character",
                "Good character is among the heaviest deeds a person can have.",
                "The Prophet ﷺ said the best of people are those with the best character, and that truthfulness leads to righteousness. Honesty in small things builds trust with people and a clean heart.",
                listOf("Returning extra change a shopkeeper gave by mistake.", "Admitting your mistake instead of blaming someone."),
                listOf("Keep one promise today, even a small one.", "Speak kindly to family at home.", "If you make a mistake, admit it."),
                listOf(QuizQ("Who are the best people, according to Sahih al-Bukhari 3559?", listOf("The richest", "Those with the best character", "The most famous"), 1),
                    QuizQ("Truthfulness leads to…", listOf("Righteousness", "Trouble", "Nothing"), 0)),
                "Sahih al-Bukhari 3559; Sahih al-Bukhari 6094 and Sahih Muslim 2607"),
        ),
        books = listOf(
            Book("Riyad as-Salihin", "Imam an-Nawawi", "Hadith on character, manners and daily life, arranged by topic."),
            Book("Don't Be Sad (La Tahzan)", "Aaidh ibn Abdullah al-Qarni", "Hope and patience for hard times."),
            Book("Purification of the Heart", "Hamza Yusuf", "Healing envy, anger and other diseases of the heart."),
        ),
        videos = listOf("benefits of gratitude in Islam", "patience sabr in Islam", "good character akhlaq Islam"),
        values = listOf(
            Value("Gratitude", "If you are grateful, Allah gives you more.", "Qur'an 14:7"),
            Value("Patience", "Seek help through patience and prayer; Allah is with the patient.", "Qur'an 2:153"),
            Value("Self-reflection", "Let every soul look at what it has sent ahead for tomorrow.", "Qur'an 59:18"),
            Value("Good character", "The best of you are those with the best character.", "Sahih al-Bukhari 3559"),
            Value("Honesty", "Truthfulness leads to righteousness, and righteousness leads to Paradise.", "Sahih al-Bukhari 6094, Sahih Muslim 2607"),
            Value("Discipline", "The most beloved deeds to Allah are those done regularly, even if small.", "Sahih al-Bukhari 6464, Sahih Muslim 783"),
            Value("Self-control", "The strong one is the one who controls himself when angry.", "Sahih al-Bukhari 6114, Sahih Muslim 2609"),
            Value("Intention", "Actions are judged by intentions.", "Sahih al-Bukhari 1, Sahih Muslim 1907"),
        ),
    )

    val creativity = DevArea(
        "creativity", "Creativity & Mindset", "Growth mindset, new ideas, curiosity", "Creativity",
        tips = listOf(
            "Say 'I can't do this yet' — the word 'yet' keeps the door open.",
            "Write down 5 ideas, even silly ones. Quantity leads to quality.",
            "Take a walk when you are stuck; ideas often come while moving.",
            "Ask 'what if…?' about something you use every day.",
            "Learn one small new thing today.",
        ),
        challenges = listOf(
            "Draw, write or build something for 15 minutes.",
            "Find 3 new uses for a common object.",
            "Learn one new word and use it in a sentence.",
            "Try a new route or a new way of doing a routine task.",
            "Write down a mistake and one thing it taught you.",
        ),
        lessons = listOf(
            RichLesson("create_growth", "Creativity", "Growth mindset",
                "Abilities grow with effort, good methods and help from others.",
                "With a fixed mindset, people believe talent is fixed and avoid challenges. With a growth mindset, people see challenges as a way to grow, learn from feedback, and keep trying with better strategies.",
                listOf("'I am bad at maths' becomes 'I am not good at maths yet; I will practise fractions daily.'", "Asking a teacher for feedback instead of hiding a weak answer."),
                listOf("Notice one fixed thought you have.", "Add the word 'yet' to it.", "Choose one strategy to practise this week."),
                listOf(QuizQ("A growth mindset believes abilities…", listOf("Never change", "Grow with effort and good methods", "Are only luck"), 1),
                    QuizQ("Which sentence shows a growth mindset?", listOf("'I can't do it yet'", "'I will never get it'", "'Some people are just born smart'"), 0))),
            RichLesson("create_ideas", "Creativity", "Getting new ideas",
                "Creativity is a skill you can practise, not a gift for a few.",
                "New ideas often come from combining old ones, asking questions, and writing many options before judging them. Separate idea time from judging time: first write freely, then choose the best.",
                listOf("Combining a calendar and a to-do list into one planner.", "Writing 10 title ideas for a school project, then picking one."),
                listOf("Pick a small problem.", "Write 10 ideas in 10 minutes without judging.", "Choose the best one and try it."),
                listOf(QuizQ("When should you judge ideas?", listOf("While writing them", "After writing many freely", "Never"), 1),
                    QuizQ("Where do new ideas often come from?", listOf("Combining old ideas", "Only from geniuses", "Nowhere"), 0))),
            RichLesson("create_curiosity", "Creativity", "Curiosity",
                "Curious people keep learning all their life.",
                "Curiosity means asking 'why' and 'how' and enjoying not knowing yet. It makes learning easier because the mind wants the answer. You can grow curiosity by asking questions, reading widely and trying new things.",
                listOf("Asking how a mobile phone battery stores energy and looking it up.", "Trying a new type of book."),
                listOf("Write one question you are curious about.", "Spend 15 minutes finding the answer.", "Share what you learned with someone."),
                listOf(QuizQ("What does curiosity make easier?", listOf("Learning", "Sleeping", "Nothing"), 0),
                    QuizQ("How can you grow curiosity?", listOf("Ask questions and try new things", "Avoid new things", "Only watch short videos"), 0))),
        ),
        books = listOf(
            Book("Mindset: The New Psychology of Success", "Carol S. Dweck", "The research behind the growth mindset."),
            Book("Steal Like an Artist", "Austin Kleon", "Simple ideas for being creative every day."),
            Book("The Creative Habit", "Twyla Tharp", "Creativity as a daily practice."),
        ),
        videos = listOf("growth mindset for students", "how to be more creative", "curiosity and learning"),
    )

    val all: List<DevArea> = listOf(self, communication, spiritual, creativity)
    val lessons: List<RichLesson> = all.flatMap { it.lessons }

    fun area(key: String): DevArea? = all.firstOrNull { it.key == key }
    fun lesson(key: String): RichLesson? = lessons.firstOrNull { it.key == key }

    /** Same tip / challenge for everyone on a given day, a different one the next day. */
    fun tipOf(a: DevArea, day: Long): String = a.tips[Math.floorMod(day + a.key.length, a.tips.size.toLong()).toInt()]
    fun challengeOf(a: DevArea, day: Long): String = a.challenges[Math.floorMod(day, a.challenges.size.toLong()).toInt()]

    /** Interest names (Personalise) → lesson areas, for both the older lessons and these. */
    val INTEREST_AREAS: Map<String, Set<String>> = mapOf(
        "Self Improvement" to setOf("Self"), "Communication" to setOf("Communication", "Relationships"),
        "Spirituality" to setOf("Spiritual", "Character"), "Creativity" to setOf("Creativity"),
        "Learning" to setOf("Learning"), "Reading" to setOf("Learning"), "Career" to setOf("Career"),
        "Productivity" to setOf("Career"), "Money" to setOf("Money"), "Relationships" to setOf("Relationships"),
        "Character" to setOf("Character", "Spiritual"),
    )

    /**
     * Up to [n] lessons not finished yet, from the person's interests (all areas when none are chosen or all of
     * theirs are finished). [pool] is (key, area) of every lesson. The order changes day by day.
     */
    fun recommend(pool: List<Pair<String, String>>, interests: Set<String>, done: Set<String>, day: Long, n: Int = 3): List<String> {
        val areas = interests.flatMap { INTEREST_AREAS[it].orEmpty() }.toSet()
        val open = pool.filter { it.first !in done }
        val mine = open.filter { it.second in areas }.ifEmpty { open }
        if (mine.isEmpty()) return emptyList()
        val start = Math.floorMod(day, mine.size.toLong()).toInt()
        return (mine.drop(start) + mine.take(start)).take(n).map { it.first }
    }
}
