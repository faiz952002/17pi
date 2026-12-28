package com.seventeenpi.engine.growth

/*
 * Built-in content for the Personal Development system, written for 17π (Dec 2026). Plain guidance, not medical,
 * financial or legal advice. Public-domain books only for "key ideas".
 */

/** A guided session: steps read on screen (and aloud if the person wants), each for [secondsPerStep]. */
data class GuidedSession(val key: String, val area: String, val title: String, val minutes: Int, val steps: List<String>) {
    val secondsPerStep: Int get() = (minutes * 60 / steps.size).coerceAtLeast(10)
}

data class WorkoutStep(val name: String, val seconds: Int, val how: String)
data class Workout(val key: String, val title: String, val level: String, val kind: String, val steps: List<WorkoutStep>) {
    val minutes: Int get() = (steps.sumOf { it.seconds } + 59) / 60
}

data class Lesson(val key: String, val area: String, val title: String, val points: List<String>, val practice: String)
data class CareerPath(val key: String, val title: String, val steps: List<String>)
data class Word(val word: String, val meaning: String, val hindi: String, val example: String)
data class Fact(val question: String, val options: List<String>, val answer: Int, val note: String)
data class KeyIdeas(val book: String, val author: String, val ideas: List<String>)

object LifeContent {
    val sessions: List<GuidedSession> = listOf(
        GuidedSession("meditate5", "Meditation", "5-minute calm meditation", 5, listOf(
            "Sit comfortably. Let your hands rest. Close your eyes or look softly at the floor.",
            "Notice your breath. Do not change it. Just feel the air going in and out.",
            "When your mind wanders, that is normal. Gently bring it back to the breath.",
            "Feel your feet on the floor and the weight of your body. You are here, now.",
            "Breathe a little slower. Let your shoulders drop.",
            "Before you finish, think of one kind thing you will do today. Open your eyes slowly.",
        )),
        GuidedSession("bodyscan", "Meditation", "Body scan for stress", 8, listOf(
            "Lie down or sit back. Take three slow breaths.",
            "Bring attention to your feet. Notice warmth, pressure or nothing at all.",
            "Move up to your legs and knees. If you find tension, breathe into it and let it soften.",
            "Notice your stomach and chest rising and falling.",
            "Relax your hands, arms and shoulders.",
            "Soften your jaw, your eyes and your forehead.",
            "Feel your whole body at once, breathing calmly.",
            "Take one deep breath and slowly come back.",
        )),
        GuidedSession("urge", "Stress", "Riding out an urge", 5, listOf(
            "An urge is a wave. It rises, peaks and falls, usually within minutes. You do not have to act on it.",
            "Name it: \"I am feeling an urge.\" Naming it gives you a little distance.",
            "Breathe in for 4, out for 6. A longer out-breath calms the body.",
            "Notice where you feel it in the body. Watch it like weather passing.",
            "Change your place: stand up, drink water, open a window or step outside.",
            "Remind yourself why you are doing this. The wave is already getting smaller.",
        )),
        GuidedSession("ground", "Stress", "5-4-3-2-1 grounding", 3, listOf(
            "Look around and name 5 things you can see.",
            "Name 4 things you can touch, and feel them.",
            "Name 3 things you can hear.",
            "Name 2 things you can smell, or two smells you like.",
            "Name 1 thing you can taste, or take a sip of water. You are safe in this moment.",
        )),
        GuidedSession("focus", "Focus", "Focus training: counting breaths", 5, listOf(
            "Sit upright. Count each out-breath: one, two, three… up to ten.",
            "If you lose count, start again at one. No judgment, that is the training.",
            "Keep counting. Each return to one is a repetition, like lifting a weight.",
            "Notice how your attention feels now: a bit steadier.",
            "Finish by choosing the one task you will focus on next.",
        )),
        GuidedSession("positive", "Positive thinking", "Reframing a hard thought", 4, listOf(
            "Bring to mind one thought that is bothering you.",
            "Ask: is this thought a fact, or a guess about the future?",
            "Ask: what would I say to a friend who had this thought?",
            "Write or say a kinder, true version of the thought.",
            "Choose one small action that the kinder thought makes possible.",
        )),
        GuidedSession("confidence", "Self-confidence", "Building self-confidence", 4, listOf(
            "Remember one thing you did well, however small.",
            "Notice what strength helped you then: patience, effort, honesty or courage.",
            "Stand or sit tall for a few breaths. Let your body feel steady.",
            "Pick one small brave step for today, like asking a question or starting a task.",
            "Tell yourself: \"I can do hard things, one step at a time.\"",
        )),
        GuidedSession("emotions", "Emotional intelligence", "Understanding a feeling", 4, listOf(
            "Pause and ask: what am I feeling right now? Try to name it exactly: tired, worried, lonely, angry, bored.",
            "Where do you feel it in your body?",
            "What might this feeling be telling you that you need: rest, connection, fairness, a break?",
            "How could you meet that need in a healthy way?",
            "Thank the feeling for its message and choose your next step.",
        )),
        GuidedSession("gratitude", "Gratitude", "Gratitude moment", 3, listOf(
            "Think of one person you are grateful for, and why.",
            "Think of one thing about your body or health you are grateful for.",
            "Think of one small thing today that went well.",
            "Let yourself feel the gratitude for a few breaths. Consider telling that person.",
        )),
        GuidedSession("sleep", "Meditation", "Wind down for sleep", 6, listOf(
            "Put the phone away from the bed after this session.",
            "Breathe in for 4, hold for 4, breathe out for 6.",
            "Let each out-breath make your body heavier on the bed.",
            "If thoughts come, imagine putting them on a shelf until tomorrow.",
            "Relax your face, your hands and your feet.",
            "Keep breathing slowly. Let sleep come when it comes.",
        )),
    )

    val workouts: List<Workout> = listOf(
        Workout("home_beginner", "Home workout · beginner", "Beginner", "Home workout", listOf(
            WorkoutStep("March on the spot", 60, "Lift your knees gently, swing your arms."),
            WorkoutStep("Wall push-ups", 45, "Hands on a wall at shoulder height, bend elbows, push back."),
            WorkoutStep("Rest", 15, "Breathe."),
            WorkoutStep("Chair squats", 45, "Sit back towards a chair, touch it lightly, stand up."),
            WorkoutStep("Rest", 15, "Breathe."),
            WorkoutStep("Standing knee raises", 45, "Lift one knee then the other, stand tall."),
            WorkoutStep("Rest", 15, "Breathe."),
            WorkoutStep("Glute bridge", 45, "Lie on your back, knees bent, lift your hips, lower slowly."),
            WorkoutStep("Rest", 15, "Breathe."),
            WorkoutStep("Plank on knees", 30, "Forearms down, back straight, hold."),
            WorkoutStep("Cool down: deep breaths", 60, "Walk slowly and breathe deeply."),
        )),
        Workout("home_inter", "Home workout · intermediate", "Intermediate", "Home workout", listOf(
            WorkoutStep("Jumping jacks", 60, "Light and steady. Step instead of jumping if needed."),
            WorkoutStep("Push-ups", 40, "Knees down if needed. Keep your body in one line."),
            WorkoutStep("Rest", 20, "Breathe."),
            WorkoutStep("Squats", 45, "Feet shoulder width, sit back, chest up."),
            WorkoutStep("Rest", 20, "Breathe."),
            WorkoutStep("Lunges", 45, "Step forward, both knees bend, push back. Switch legs."),
            WorkoutStep("Rest", 20, "Breathe."),
            WorkoutStep("Plank", 40, "Forearms down, body straight, hold."),
            WorkoutStep("Rest", 20, "Breathe."),
            WorkoutStep("Mountain climbers", 40, "From a plank, bring knees towards chest one by one."),
            WorkoutStep("Cool down: stretch legs", 60, "Gentle stretches for thighs and calves."),
        )),
        Workout("stretch", "Daily stretching", "All levels", "Stretching", listOf(
            WorkoutStep("Neck rolls", 40, "Slowly roll your head in half circles. No forcing."),
            WorkoutStep("Shoulder rolls", 40, "Roll shoulders back, then forward."),
            WorkoutStep("Side stretch", 40, "Reach one arm over your head, lean gently. Switch."),
            WorkoutStep("Forward fold", 40, "Bend forward from the hips, knees soft."),
            WorkoutStep("Hamstring stretch", 60, "Sit, one leg straight, reach towards the foot. Switch."),
            WorkoutStep("Hip opener", 60, "Lunge position, hips forward gently. Switch."),
            WorkoutStep("Child's pose", 60, "Kneel, sit back on heels, arms forward, breathe."),
        )),
        Workout("yoga", "Gentle yoga flow", "Beginner", "Yoga", listOf(
            WorkoutStep("Mountain pose", 40, "Stand tall, feet together, breathe."),
            WorkoutStep("Cat-cow", 60, "On hands and knees, round then arch your back with the breath."),
            WorkoutStep("Downward dog", 40, "Hips up, heels towards the floor, knees soft."),
            WorkoutStep("Cobra", 30, "On your stomach, lift your chest gently with your back."),
            WorkoutStep("Child's pose", 45, "Rest and breathe."),
            WorkoutStep("Tree pose", 60, "Stand on one leg, other foot on calf or thigh (not knee). Switch."),
            WorkoutStep("Seated twist", 60, "Sit, twist gently to each side."),
            WorkoutStep("Rest lying down", 60, "Lie on your back, arms relaxed, breathe."),
        )),
        Workout("desk", "Desk break (5 minutes)", "All levels", "Stretching", listOf(
            WorkoutStep("Stand and reach up", 30, "Stretch tall, breathe in."),
            WorkoutStep("Wrist circles", 30, "Circle both wrists slowly."),
            WorkoutStep("Seated twist", 40, "Turn gently to each side."),
            WorkoutStep("Chest opener", 30, "Hands behind back, open the chest."),
            WorkoutStep("Eye rest", 30, "Look at something far away, blink slowly."),
            WorkoutStep("Walk around", 120, "Walk, drink some water."),
        )),
    )

    val lessons: List<Lesson> = listOf(
        // Money
        Lesson("money_budget", "Money", "Make a simple budget", listOf(
            "Write your monthly income (what really comes in).",
            "List needs first: rent, food, travel, bills, education.",
            "Then savings: try to save a fixed part as soon as money comes in, even a small amount.",
            "Then wants: eating out, shopping, entertainment — with a limit.",
            "Track spending for a month to see where money really goes.",
        ), "Add this month's limits in Budget for 3 categories."),
        Lesson("money_emergency", "Money", "An emergency fund", listOf(
            "An emergency fund is money kept aside only for real emergencies: illness, job loss, urgent repairs.",
            "Many people aim for a few months of basic expenses, built slowly over time.",
            "Keep it separate from daily spending so it is not used by accident.",
            "Refill it after you use it.",
        ), "Create a saving goal called Emergency fund."),
        Lesson("money_debt", "Money", "Borrowing carefully", listOf(
            "Before borrowing, read the full cost: interest, fees and what happens if you pay late.",
            "Credit card balances that are not paid in full can grow quickly.",
            "If you have several debts, list them with their interest rates and dues.",
            "Avoid borrowing for wants; be very careful with instant-loan apps and always check they are genuine.",
        ), "Write down every amount you owe and its due date."),
        Lesson("money_scams", "Money", "Staying safe from scams", listOf(
            "Never share OTPs, PINs or passwords with anyone, even if they say they are from a bank.",
            "Real offers do not ask you to pay first to receive money or a prize.",
            "Check links carefully; type the bank's address yourself.",
            "If you are unsure, stop, hang up and call the official number.",
        ), "Tell one family member these four rules."),
        Lesson("money_spend", "Money", "Spending with intention", listOf(
            "Wait 24 hours before buying something you want but do not need.",
            "Ask: will I still value this in a month?",
            "Unsubscribe from shopping messages that tempt you.",
            "Spend more on what truly matters to you, less on what does not.",
        ), "Note one purchase this week you decided not to make."),
        Lesson("money_learn", "Money", "Learning before investing", listOf(
            "Saving and investing are different: savings are for safety, investments carry risk.",
            "Higher promised returns usually mean higher risk. Guaranteed high returns are a warning sign.",
            "Learn the basics from official investor-education sources before putting money anywhere.",
            "17π gives education only, not investment advice. For decisions, talk to a registered adviser.",
        ), "Read one official investor-education page this week."),
        // Career skills
        Lesson("comm", "Career", "Clear communication", listOf(
            "Start with the main point, then give details.",
            "Use simple words and short sentences.",
            "Check understanding: \"Does that make sense?\"",
            "Listen fully before replying; do not plan your answer while the other person speaks.",
        ), "In your next conversation, summarise what the other person said before answering."),
        Lesson("lead", "Career", "Leadership basics", listOf(
            "Leadership is helping a group reach a goal, with or without a title.",
            "Be clear about the goal and each person's part.",
            "Give credit to others; take responsibility for mistakes.",
            "Keep promises — trust is built by small kept promises.",
        ), "Offer to organise one small task for your family, class or team."),
        Lesson("speak", "Career", "Public speaking", listOf(
            "Know your 3 main points; you do not need to memorise every word.",
            "Practise aloud, standing, at least three times.",
            "Nervousness is normal; slow breathing before you start helps.",
            "Look at a few friendly faces and speak a little slower than usual.",
        ), "Record a 1-minute talk on your phone about something you know well."),
        Lesson("interview", "Career", "Interview preparation", listOf(
            "Research the organisation and the role.",
            "Prepare short stories: a challenge you faced, what you did, the result.",
            "Practise common questions: tell me about yourself, strengths, why this role.",
            "Prepare two questions to ask them. Be on time, honest and polite.",
        ), "Write your answer to \"Tell me about yourself\" in 5 sentences."),
        Lesson("resume", "Career", "A better resume", listOf(
            "Keep it to one or two pages, easy to read.",
            "For each role or project, show what you did and the result, with numbers when true.",
            "Match the skills to the job you are applying for.",
            "Check spelling twice; ask someone to read it.",
        ), "Rewrite one line of your resume to show a result."),
        Lesson("writing", "Career", "Professional writing", listOf(
            "Put the purpose in the first line.",
            "One idea per paragraph; short paragraphs.",
            "Be polite and specific: what you need, by when.",
            "Read it once more before sending.",
        ), "Rewrite your last important message using these rules."),
        Lesson("time", "Career", "Time management", listOf(
            "Plan tomorrow tonight: choose your top 3 tasks.",
            "Do the most important task first, when your energy is best.",
            "Work in focused blocks (for example 25 minutes) with short breaks.",
            "Say no, politely, to things that do not fit your priorities.",
        ), "Use the Pomodoro timer for your most important task today."),
        Lesson("decide", "Career", "Making decisions", listOf(
            "Write the decision and your options.",
            "List what matters most to you (values, cost, time, people affected).",
            "Score each option; consider what you would advise a friend.",
            "Decide, act, and review later what you learned.",
        ), "Use this for one decision you have been delaying."),
        Lesson("problem", "Learning", "Problem solving", listOf(
            "Define the problem in one sentence.",
            "Find the cause, not just the symptom: ask \"why?\" a few times.",
            "List possible solutions without judging them first.",
            "Pick one, try it, check the result, and adjust.",
        ), "Apply the steps to one small problem at home or work."),
        Lesson("critical", "Learning", "Critical thinking", listOf(
            "Ask: what is the claim, and what is the evidence?",
            "Who benefits if I believe this?",
            "Look for another trustworthy source before sharing news.",
            "Be willing to change your mind when evidence is strong.",
        ), "Before forwarding the next message you receive, check it from one reliable source."),
        // Relationships
        Lesson("family", "Relationships", "Time with family", listOf(
            "Give full attention: phone away during meals or talks.",
            "Ask open questions: \"What was the best part of your day?\"",
            "Notice and thank people for small things they do.",
            "Plan one simple shared activity each week.",
        ), "Eat one meal today with no phones at the table."),
        Lesson("listen", "Relationships", "Listening skills", listOf(
            "Look at the person and let them finish.",
            "Show you are listening: nod, short words like \"I see\".",
            "Reflect back: \"So you felt… because…\"",
            "Ask before advising: \"Do you want ideas, or just to be heard?\"",
        ), "Practise reflecting back once today."),
        Lesson("conflict", "Relationships", "Healthy disagreements", listOf(
            "Talk about the problem, not the person's character.",
            "Use \"I feel… when… because…\" instead of blame.",
            "Take a break if voices rise; agree to continue later.",
            "Look for a solution both can accept.",
        ), "Think of one recent argument and how you could say it with \"I feel…\"."),
        Lesson("social", "Relationships", "Social confidence", listOf(
            "Start small: greet one new person or ask one question.",
            "People enjoy talking about their interests — be curious.",
            "Awkward moments are normal and quickly forgotten.",
            "Each small step makes the next one easier.",
        ), "Start one short friendly conversation this week."),
        // Character
        Lesson("empathy", "Character", "Empathy", listOf(
            "Empathy is trying to understand how someone else feels.",
            "Imagine their day, their worries and their side.",
            "You can understand someone without agreeing with them.",
            "Show it in small ways: patience, a kind word, help.",
        ), "Ask someone today how they are really doing, and listen."),
        Lesson("anger", "Character", "Handling anger", listOf(
            "Anger is a normal feeling; what matters is what we do with it.",
            "Notice early signs: hot face, tight fists, fast breathing.",
            "Pause: breathe slowly, count to ten, or step away.",
            "When calm, say what you need clearly and respectfully.",
        ), "Choose your pause plan now, before you need it."),
        Lesson("patience", "Character", "Patience", listOf(
            "Most good things grow slowly: skills, trust, health.",
            "When waiting, use the time: breathe, read, plan.",
            "With people, remember everyone is learning something.",
            "Celebrate small progress instead of waiting for the finish.",
        ), "Next time you feel impatient, take three slow breaths before reacting."),
        Lesson("respect", "Character", "Respect and responsibility", listOf(
            "Treat others as you want to be treated, including people with less power.",
            "Keep your word; if you cannot, say so early.",
            "Own your mistakes and repair them.",
            "Take care of shared spaces and things.",
        ), "Fix one small thing you have been putting off."),
        Lesson("honesty", "Character", "Honesty", listOf(
            "Honesty builds trust that lasts.",
            "Be honest kindly: true words with care.",
            "Admit what you do not know.",
            "Small honest choices shape who we become.",
        ), "Notice one moment today where you choose honesty."),
    )

    val careers: List<CareerPath> = listOf(
        CareerPath("dev", "Software developer", listOf(
            "Learn one language well (for example Python or Kotlin)", "Build 3 small projects and share the code",
            "Learn Git and how teams work together", "Learn basic data structures and problem solving",
            "Make a portfolio and resume", "Practise interviews and apply for internships or jobs")),
        CareerPath("data", "Data analyst", listOf(
            "Learn spreadsheets deeply (formulas, pivot tables)", "Learn basic statistics", "Learn SQL",
            "Learn a charting tool or Python for data", "Analyse 3 public datasets and write what you found", "Build a portfolio and apply")),
        CareerPath("design", "Designer", listOf(
            "Learn design basics: layout, colour, type", "Learn a design tool", "Redesign 3 everyday apps or posters",
            "Ask for feedback and improve", "Build a portfolio", "Apply for freelance or junior roles")),
        CareerPath("teach", "Teacher", listOf(
            "Choose your subject and level", "Complete the required qualification for your region",
            "Practise explaining topics simply", "Volunteer to tutor", "Learn classroom management", "Apply to schools or start tutoring")),
        CareerPath("gov", "Government job preparation", listOf(
            "Choose the exam and read the official notice and syllabus", "Collect the official previous papers",
            "Make a daily study timetable", "Practise mock tests every week", "Revise weak topics", "Apply on the official website only")),
        CareerPath("biz", "Start a small business", listOf(
            "Pick a problem people pay to solve", "Talk to 10 possible customers", "Start very small and test the idea",
            "Keep simple accounts from day one", "Learn the registrations your business needs", "Improve from customer feedback")),
        CareerPath("health", "Healthcare worker", listOf(
            "Choose the role (nursing, pharmacy, lab technician…)", "Learn the official qualification route",
            "Prepare for the entrance exam if needed", "Volunteer or shadow to see the work", "Complete training and registration", "Apply for positions")),
    )

    val words: List<Word> = listOf(
        Word("Consistent", "doing something the same way over time", "lagatar, niyamit", "Small but consistent effort beats big bursts."),
        Word("Resilient", "able to recover after difficulty", "mushkil ke baad sambhalne wala", "She stayed resilient after failing the first exam."),
        Word("Diligent", "careful and hard-working", "mehnati", "A diligent student revises every day."),
        Word("Integrity", "being honest and having strong values", "imaandari", "He showed integrity by returning the extra money."),
        Word("Empathy", "understanding another person's feelings", "hamdardi, samvedna", "Empathy makes us better friends."),
        Word("Procrastinate", "to delay something you should do", "taalna", "Don't procrastinate; start with five minutes."),
        Word("Gratitude", "the feeling of being thankful", "shukriya, kritagyata", "Writing gratitude lists improves mood for many people."),
        Word("Discipline", "doing what is needed even when you don't feel like it", "anushasan", "Discipline helps when motivation is low."),
        Word("Humble", "not thinking you are better than others", "vinamra", "Even after winning, he stayed humble."),
        Word("Curious", "wanting to learn or know", "jigyasu", "Curious people ask good questions."),
        Word("Persevere", "to keep trying despite difficulty", "date rehna", "Persevere, and the skill will come."),
        Word("Priority", "something more important than other things", "praathmikta", "My first priority today is the report."),
        Word("Accountable", "responsible for your actions", "jawabdeh", "A buddy keeps me accountable."),
        Word("Habit", "something you do regularly, often automatically", "aadat", "Reading at night became a habit."),
        Word("Mindful", "aware of the present moment", "sachet, dhyaanpurvak", "Eat mindfully, without the phone."),
        Word("Optimistic", "hopeful about the future", "aashavaadi", "Stay optimistic but realistic."),
        Word("Feedback", "comments on how well something was done", "pratikriya", "Ask for feedback to improve."),
        Word("Goal", "something you want to achieve", "lakshya", "Write your goal where you can see it."),
        Word("Focus", "giving attention to one thing", "dhyaan", "Turn off notifications to focus."),
        Word("Courage", "the ability to do something that frightens you", "himmat", "It takes courage to ask for help."),
        Word("Patient", "able to wait calmly", "dhairyavaan", "Be patient with yourself while learning."),
        Word("Generous", "willing to give and share", "udaar", "She is generous with her time."),
        Word("Reliable", "can be trusted to do what is expected", "bharosemand", "Be reliable: keep your promises."),
        Word("Efficient", "doing something well without wasting time", "kushal", "A checklist makes the work efficient."),
        Word("Sincere", "honest and genuine", "sachcha", "Give a sincere apology."),
        Word("Ambitious", "having a strong wish to succeed", "mahatvakanshi", "Ambitious goals need daily steps."),
        Word("Calm", "peaceful, not excited or angry", "shaant", "Take a breath and stay calm."),
        Word("Adapt", "to change to fit a new situation", "dhal jaana", "Good learners adapt quickly."),
        Word("Respect", "a feeling of admiration and good treatment", "izzat, samman", "Treat everyone with respect."),
        Word("Responsible", "having a duty and doing it", "zimmedaar", "Be responsible for your choices."),
        Word("Wisdom", "good judgment from knowledge and experience", "buddhimatta", "Wisdom is knowing what matters."),
        Word("Kindness", "being friendly, generous and caring", "dayalutaa", "A small act of kindness can change a day."),
        Word("Reflect", "to think carefully about something", "vichaar karna", "Reflect on your day before sleeping."),
        Word("Milestone", "an important stage in progress", "padaav", "Finishing the first chapter is a milestone."),
        Word("Balance", "a healthy mix of different things", "santulan", "Keep a balance of work and rest."),
        Word("Commit", "to promise to do something", "vachan dena", "Commit to ten minutes a day."),
    )

    val facts: List<Fact> = listOf(
        Fact("How many continents are there?", listOf("5", "6", "7", "8"), 2, "Asia, Africa, North America, South America, Antarctica, Europe and Australia."),
        Fact("Which planet is closest to the Sun?", listOf("Venus", "Mercury", "Mars", "Earth"), 1, "Mercury is the closest planet to the Sun."),
        Fact("What gas do plants take in for photosynthesis?", listOf("Oxygen", "Nitrogen", "Carbon dioxide", "Hydrogen"), 2, "Plants use carbon dioxide, water and sunlight."),
        Fact("How many days are in a leap year?", listOf("364", "365", "366", "367"), 2, "A leap year has 366 days."),
        Fact("What is the largest ocean?", listOf("Atlantic", "Indian", "Arctic", "Pacific"), 3, "The Pacific is the largest ocean."),
        Fact("Water boils at sea level at…", listOf("90 °C", "100 °C", "110 °C", "120 °C"), 1, "100 °C at normal sea-level pressure."),
        Fact("What is the longest river in India?", listOf("Yamuna", "Godavari", "Ganga", "Narmada"), 2, "The Ganga is the longest river in India."),
        Fact("Which organ pumps blood through the body?", listOf("Lungs", "Heart", "Liver", "Kidneys"), 1, "The heart pumps blood."),
        Fact("How many sides does a hexagon have?", listOf("5", "6", "7", "8"), 1, "A hexagon has 6 sides."),
        Fact("What is the national animal of India?", listOf("Lion", "Elephant", "Tiger", "Peacock"), 2, "The Bengal tiger is India's national animal."),
        Fact("Light from the Sun reaches Earth in about…", listOf("8 seconds", "8 minutes", "8 hours", "8 days"), 1, "About 8 minutes."),
        Fact("What is the freezing point of water?", listOf("0 °C", "4 °C", "-10 °C", "10 °C"), 0, "Water freezes at 0 °C."),
        Fact("Which is the smallest prime number?", listOf("0", "1", "2", "3"), 2, "2 is the smallest prime number."),
        Fact("Who wrote the Indian national anthem?", listOf("Bankim Chandra Chattopadhyay", "Rabindranath Tagore", "Sarojini Naidu", "Premchand"), 1, "Rabindranath Tagore wrote Jana Gana Mana."),
        Fact("How many bones are in the adult human body (about)?", listOf("106", "206", "306", "406"), 1, "About 206 bones."),
    )

    val keyIdeas: List<KeyIdeas> = listOf(
        KeyIdeas("Meditations", "Marcus Aurelius (2nd century)", listOf(
            "Focus on what you can control: your choices and responses.",
            "Each day you may meet difficult people; meet them with patience.",
            "Do your duty well, whether anyone notices or not.",
            "Life is short; spend it on what is good and true.")),
        KeyIdeas("The Autobiography", "Benjamin Franklin (1791)", listOf(
            "He chose 13 virtues (like order, frugality, sincerity) and practised one each week.",
            "He tracked his faults daily in a small book — an early habit tracker.",
            "Plan your day: he asked each morning \"What good shall I do this day?\" and each night \"What good have I done?\"")),
        KeyIdeas("The Art of War", "Sun Tzu (ancient)", listOf(
            "Know yourself and the situation before acting.",
            "Prepare carefully; most success is won before the challenge begins.",
            "Avoid needless conflict when a better path exists.")),
        KeyIdeas("Self-Help", "Samuel Smiles (1859)", listOf(
            "Steady effort and good habits matter more than talent alone.",
            "Learn from the lives of people who overcame hardship.",
            "Character is built by daily conduct.")),
    )

    val kindness: List<String> = listOf(
        "Thank someone who helps you every day", "Call a relative you have not spoken to in a while", "Help with a chore at home without being asked",
        "Say something encouraging to a friend", "Share food or water with someone", "Listen to someone without checking your phone",
        "Write a short thank-you message", "Help an elderly person with something", "Pick up litter in your area", "Forgive a small mistake someone made",
        "Teach someone something you know", "Smile and greet the people you meet", "Give a sincere compliment", "Let someone go first",
    )

    val reflectionPrompts: List<String> = listOf(
        "When was I patient today?", "Did I keep my word today?", "How did I treat people who could do nothing for me?",
        "What made me angry today, and how did I respond?", "Who did I help today?", "What would I do differently tomorrow?",
        "When was I honest even though it was hard?",
    )

    /** Same items for the whole day, different each day. */
    fun <T> daily(list: List<T>, day: Long, count: Int): List<T> {
        if (list.isEmpty()) return emptyList()
        val start = Math.floorMod(day * 7, list.size.toLong()).toInt()
        return (0 until minOf(count, list.size)).map { list[(start + it) % list.size] }
    }

    /** Four meanings for a word quiz: the right one plus three others, in a day-stable order. */
    fun wordQuiz(day: Long, index: Int): Pair<Word, List<String>> {
        val w = daily(words, day, 5)[index % 5]
        val others = words.filter { it != w }.let { daily(it, day + index, 3) }.map { it.meaning }
        val opts = (others + w.meaning).sortedBy { (it.hashCode() xor day.toInt()) }
        return w to opts
    }
}
