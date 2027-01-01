package com.seventeenpi.feature.growth.life

import androidx.compose.runtime.Composable

/** Entry points for navigation (keeps AppNavigation short). */
object Life {
    @Composable fun lesson(key: String, back: () -> Unit) = LessonScreen(key, back)
    @Composable fun session(key: String, d: LifeData, vm: LifeViewModel, back: () -> Unit) = SessionScreen(key, d, vm, back)
    @Composable fun workout(key: String, d: LifeData, vm: LifeViewModel, back: () -> Unit) = WorkoutScreen(key, d, vm, back)
    @Composable fun mind(d: LifeData, vm: LifeViewModel, back: () -> Unit, breathing: () -> Unit, session: (String) -> Unit, memory: () -> Unit, journal: () -> Unit, chat: () -> Unit, lesson: (String) -> Unit) =
        MindDevScreen(d, vm, back, breathing, session, memory, journal, chat, lesson)
    @Composable fun memory(d: LifeData, back: () -> Unit) = MemoryScreen(d, back)
    @Composable fun fitness(d: LifeData, vm: LifeViewModel, back: () -> Unit, workout: (String) -> Unit) = FitnessScreen(d, vm, back, workout)
    @Composable fun learning(d: LifeData, vm: LifeViewModel, back: () -> Unit, courses: () -> Unit, skills: () -> Unit, lesson: (String) -> Unit) = LearningHubScreen(d, vm, back, courses, skills, lesson)
    @Composable fun career(d: LifeData, vm: LifeViewModel, back: () -> Unit, lesson: (String) -> Unit, courses: () -> Unit) = CareerScreen(d, vm, back, lesson, courses)
    @Composable fun productivity(d: LifeData, vm: LifeViewModel, back: () -> Unit, focus: () -> Unit) = ProductivityHubScreen(d, vm, back, focus)
    @Composable fun habits(d: LifeData, vm: LifeViewModel, back: () -> Unit) = HabitsScreen(d, vm, back)
    @Composable fun goals(d: LifeData, vm: LifeViewModel, back: () -> Unit, daily: () -> Unit, lesson: (String) -> Unit) = LifeGoalsScreen(d, vm, back, daily, lesson)
    @Composable fun money(d: LifeData, vm: LifeViewModel, back: () -> Unit, lesson: (String) -> Unit) = MoneyScreen(d, vm, back, lesson)
    @Composable fun people(character: Boolean, d: LifeData, vm: LifeViewModel, back: () -> Unit, lesson: (String) -> Unit, journal: () -> Unit, challenges: () -> Unit) =
        PeopleScreen(character, d, vm, back, lesson, journal, challenges)
    @Composable fun coach(d: LifeData, vm: LifeViewModel, back: () -> Unit, community: () -> Unit) = CoachScreen(d, vm, back, community)
    @Composable fun journal(d: LifeData, vm: LifeViewModel, back: () -> Unit) = JournalScreen(d, vm, back)
    @Composable fun challenges(d: LifeData, vm: LifeViewModel, back: () -> Unit) = ChallengesScreen(d, vm, back)
    @Composable fun analytics(d: LifeData, goalPercent: Int?, back: () -> Unit) = AnalyticsScreen(d, goalPercent, back)
    @Composable fun area(key: String, d: LifeData, back: () -> Unit, lesson: (String) -> Unit, journal: () -> Unit) = DevAreaScreen(key, d, back, lesson, journal)
    @Composable fun settings(d: LifeData, vm: LifeViewModel, back: () -> Unit) = LifeSettingsScreen(d, vm, back)
}
