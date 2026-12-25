part: 1
title: Your First Python Program
minutes: 20
---
## Learning objectives
- Install Python and a code editor, or use a free online option
- Write and run a program that prints text
- Use variables, numbers, strings and user input
- Read a simple error message and fix it

## Setting up your tools
To write Python you need two things: the **Python interpreter**, which runs your code, and an **editor**, where you type it.

1. Go to the official website **python.org**, open Downloads and install the latest Python 3 version for your system. On Windows, tick the box **"Add Python to PATH"** during installation.
2. Install a code editor. **Visual Studio Code** (free) is popular; the simple **IDLE** editor comes with Python and is fine for beginners.
3. No computer? Free browser-based tools exist where you can type and run Python online. They are good for practice, though a local installation is better for real projects.

To check the installation, open a terminal (Command Prompt on Windows, Terminal on Mac) and type `python --version` (on some systems `python3 --version`). You should see a version number such as Python 3.12.

## Hello, world!
Create a file called `hello.py` and type:

```
print("Hello, world!")
print("I am learning Python.")
```

Run it (in VS Code press the Run button, or in a terminal type `python hello.py`). The computer shows both lines. `print()` is a **function**: a ready-made command that displays whatever you put inside the brackets. Text must be inside quotation marks — this is called a **string**.

## Variables: boxes with names
A **variable** stores a value so you can use it later. You create one with `=`, which in Python means "store", not "equals".

```
name = "Asha"
age = 21
height = 1.62
print(name, "is", age, "years old")
```

Here `name` holds a string, `age` holds a whole number (**int**) and `height` holds a decimal number (**float**). Choose meaningful names: `total_price` is much clearer than `tp`.

## Getting input from the user
`input()` waits for the user to type something and press Enter. It always gives back a **string**, even if the user types digits. To do maths, convert it with `int()` or `float()`.

```
name = input("What is your name? ")
year = int(input("What year were you born? "))
age = 2026 - year
print("Hello", name + "! You will be about", age, "this year.")
```

> Common mistake: Forgetting to convert input. `input()` returns text, so `"20" + "5"` gives `"205"`, not 25. Use `int(input(...))` when you need a number.

## Making a decision
Combine what you learned in the previous chapter with real code:

```
marks = int(input("Enter your marks: "))
if marks >= 90:
    print("Grade A")
elif marks >= 75:
    print("Grade B")
elif marks >= 50:
    print("Grade C")
else:
    print("Needs improvement")
```

Python uses **indentation** (spaces at the start of a line) to show which lines belong to the `if`. Use four spaces consistently. The colon `:` at the end of `if`, `elif` and `else` lines is required.

## Reading error messages
Errors are normal — every programmer sees them daily. Python tells you the **line number** and the **type** of problem. Read the last line of the message first.

| Error | Usual cause | Fix |
|---|---|---|
| SyntaxError | Missing colon, bracket or quote | Check the line shown, and the line before it |
| NameError | Using a variable that does not exist, or a spelling mistake | Check spelling and capital letters |
| IndentationError | Spaces at the start of lines are wrong | Use 4 spaces inside if/else blocks |
| ValueError | `int("abc")` — converting text that is not a number | Check what the user typed |

> Example: `prnt("hi")` gives NameError: name 'prnt' is not defined. The fix is simply to spell `print` correctly.

> Hindi: Error aana bilkul normal hai. Message ki aakhri line aur line number dhyaan se padho — wahi batata hai ki galti kahan hai.

## Practical exercise
1. Write a program that asks for two numbers and prints their sum, difference and product.
2. Write a program that asks for a temperature in Celsius and prints it in Fahrenheit. Formula: F = C × 9 / 5 + 32.
3. Write a program that asks for an age and prints "You can vote" if the age is 18 or more, otherwise "Not yet".
4. Break your program on purpose (remove a colon) and read the error message.

> Expert tip: Run your program after every few lines you add. Small steps make errors easy to find, because you know the mistake is in the lines you just wrote.

## Summary
You installed Python, wrote programs with `print()`, stored values in variables, read user input with `input()` and converted it with `int()` or `float()`. You used `if`, `elif` and `else` with correct indentation, and learned to read common error messages calmly.

## Key points to remember
- `print()` shows output; `input()` reads text from the user
- `=` stores a value in a variable
- Convert input with `int()` or `float()` before doing maths
- Indentation (4 spaces) and colons matter in Python
- Read the last line of an error and the line number

## Practice questions
1. Why does `"20" + "5"` give `"205"` in Python?
2. What is the difference between an int and a float?
3. What does a NameError usually mean?

## Quiz
Q: What does print("Hello") do?
- Saves a file called Hello
* Displays the text Hello on the screen
- Sends Hello to a printer
- Creates a variable called Hello
> print() displays its contents as output.
Q: What type of value does input() always return?
- An integer
- A float
* A string (text)
- A boolean
> input() returns text; convert it with int() or float() for maths.
Q: What will this code print? x = "4" + "2"
* 42
- 6
- An error
- 8
> Joining two strings puts them side by side, giving "42".
Q: In Python, what does = mean in age = 21?
- Check if age equals 21
* Store the value 21 in the variable age
- Print 21
- Delete age
> A single = assigns a value; comparison uses ==.
Q: Your program shows IndentationError. What is the most likely cause?
- A spelling mistake in a variable name
* The spaces at the start of a line inside an if block are wrong
- The computer is too slow
- The file name is wrong
> Python uses indentation to group code; inconsistent spaces cause this error.
Q: Which line correctly reads a whole number from the user?
- age = input(int("Age? "))
* age = int(input("Age? "))
- age = print(input("Age? "))
- age = "input"
> input() reads the text first; int() then converts it to a number.
