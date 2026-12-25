part: 1
title: Thinking Like a Programmer
minutes: 15
---
## Learning objectives
- Understand what a program and an algorithm are
- Break a real task into clear, ordered steps
- Use sequence, decisions and repetition to describe a solution
- Write simple pseudocode before writing real code

## What is a program?
A **program** is a list of instructions that a computer follows exactly. Computers are extremely fast but they do not guess what you mean. If an instruction is unclear or in the wrong order, the computer will do the wrong thing — quickly. Good programmers therefore spend time *thinking* before typing.

An **algorithm** is the plan: a clear, step-by-step method to solve a problem. A recipe is an algorithm for cooking. Directions to a friend's house are an algorithm for travelling. A program is an algorithm written in a language the computer understands.

> Example: An algorithm for making tea: 1) Boil water. 2) Add tea leaves. 3) Add milk and sugar if wanted. 4) Boil for two minutes. 5) Strain into a cup. If you swap steps 1 and 5, you get nothing useful — order matters.

## The three building blocks
Almost every program, from a calculator to a social media app, is built from three simple patterns:

| Building block | Meaning | Daily-life example |
|---|---|---|
| Sequence | Do steps one after another | Wash, rinse, dry |
| Selection (decision) | Choose a path depending on a condition | If it is raining, take an umbrella; otherwise don't |
| Repetition (loop) | Repeat steps while something is true | Keep stirring until the sugar dissolves |

When you can describe a task using these three, you can program it.

## Breaking problems down (decomposition)
Big problems feel impossible until you split them. Suppose you want a program that tells a student their grade. Break it down:

1. Get the student's marks.
2. Check which range the marks fall into.
3. Decide the grade for that range.
4. Show the grade.

Each step is small enough to solve on its own. This habit, called **decomposition**, is the single most important programming skill.

## Pseudocode: plan in plain words
**Pseudocode** is a plan written in simple, structured English. It is not a real programming language, so you can focus on logic without worrying about exact symbols.

```
ASK the user for marks
IF marks >= 90 THEN show "Grade A"
ELSE IF marks >= 75 THEN show "Grade B"
ELSE IF marks >= 50 THEN show "Grade C"
ELSE show "Needs improvement"
```

Notice the order of the checks: we test the highest range first. If we tested `marks >= 50` first, a student with 95 marks would wrongly get Grade C. Logic errors like this are common, and planning helps you catch them early.

> Hindi: Code likhne se pehle kaam ko chhote steps mein todo aur saral angrezi mein plan likho (pseudocode). Isse galtiyan pehle hi pakad mein aa jaati hain.

## Thinking about edge cases
An **edge case** is an unusual input that might break your plan. For the grade program, ask: What if someone types 105? What if they type -3? What if they type "abc"? Professional programmers always ask "what could go wrong?" and plan for it — for example by checking that marks are between 0 and 100.

## Practical exercise
1. Write an algorithm (numbered steps) for withdrawing money from an ATM. Include at least one decision (correct PIN or not) and one repetition (allow up to three PIN attempts).
2. Write pseudocode for a program that asks for a number and says whether it is even or odd. Hint: a number is even if it leaves no remainder when divided by 2.
3. List two edge cases for your ATM algorithm.

> Common mistake: Starting to type code straight away for a problem you have not understood. Ten minutes of planning often saves an hour of confused debugging.

> Expert tip: Explain your plan out loud to a friend — or to a toy. Programmers call this "rubber duck debugging". Saying each step aloud often reveals the missing or wrong step.

## Summary
A program is a set of exact instructions; an algorithm is the plan behind it. Every program uses sequence, selection and repetition. Break big problems into small steps, write the plan as pseudocode, and think about unusual inputs before you code.

## Key points to remember
- Computers follow instructions exactly and never guess
- Algorithm = plan; program = plan written in code
- Sequence, selection and repetition build every program
- Decompose big problems; plan with pseudocode; check edge cases

## Practice questions
1. What is the difference between an algorithm and a program?
2. Give a daily-life example of a loop and of a decision.
3. Why must the highest grade range be checked first in the grade example?

## Quiz
Q: What is an algorithm?
- A type of computer hardware
* A clear, step-by-step plan for solving a problem
- A programming language
- An error in a program
> An algorithm is the step-by-step method; a program is that method written in code.
Q: "If it is raining, take an umbrella" is an example of which building block?
- Sequence
* Selection
- Repetition
- Storage
> Choosing a path based on a condition is selection (a decision).
Q: What is pseudocode?
* A plan written in simple structured English before real code
- A secret password for programs
- A broken program
- Code that only experts can read
> Pseudocode helps you plan the logic without worrying about exact syntax.
Q: In the grade example, why is "marks >= 90" checked before "marks >= 50"?
- It makes the program shorter
* Otherwise a student with high marks would match the lower range first and get the wrong grade
- Python requires numbers in order
- It does not matter
> Conditions are checked in order; the first true one wins, so the most specific range must come first.
Q: What is an edge case?
- The last line of a program
* An unusual input that might break the program, such as negative marks
- A keyboard shortcut
- A comment in the code
> Checking unusual inputs makes programs reliable.
Q: What does decomposition mean in programming?
- Deleting old code
* Breaking a big problem into smaller steps that are easier to solve
- Making a program run faster
- Translating code into another language
> Decomposition turns a large problem into small, solvable pieces.
