part: 1
title: Formulas, Pivot Tables and Honest Charts
minutes: 20
---
## Learning objectives
- Use essential spreadsheet formulas for totals, averages, counts and conditions
- Summarise data with pivot tables
- Choose the right chart for each question
- Present insights clearly and honestly

## Formula basics
Every formula starts with `=`. You refer to cells by their column letter and row number, such as `D2`, and to ranges with a colon, such as `D2:D100`.

| Formula | What it does | Example |
|---|---|---|
| `=SUM(range)` | Adds numbers | `=SUM(F2:F100)` total revenue |
| `=AVERAGE(range)` | Mean value | `=AVERAGE(F2:F100)` average sale |
| `=MEDIAN(range)` | Middle value | Useful when a few huge values distort the average |
| `=MIN(range)` / `=MAX(range)` | Smallest / largest | Lowest and highest sale |
| `=COUNT(range)` | Counts cells with numbers | Number of sales |
| `=COUNTIF(range, condition)` | Counts cells meeting a condition | `=COUNTIF(C2:C100,"Stationery")` |
| `=SUMIF(range, condition, sum_range)` | Adds values meeting a condition | `=SUMIF(C2:C100,"Stationery",F2:F100)` |
| `=IF(condition, yes, no)` | Returns one value or another | `=IF(F2>=1000,"Large","Small")` |

To calculate revenue per row, add a column **Revenue** with `=D2*E2` (quantity × unit price), then copy it down. Spreadsheets adjust the row numbers automatically (relative references). To keep a reference fixed when copying — for example a tax rate in cell H1 — use `$H$1` (an absolute reference).

**Percentages:** share of total = part ÷ total. `=F2/SUM($F$2:$F$100)` and format the cell as a percentage.

> Hindi: Har formula "=" se shuru hota hai. SUM jodta hai, AVERAGE ausat nikaalta hai, aur SUMIF sirf un rows ko jodta hai jo shart poori karein.

## Average versus median
The **average (mean)** is the total divided by the count. The **median** is the middle value when numbers are sorted. If most sales are ₹200–₹500 but one is ₹50,000, the average jumps up and no longer represents a typical sale; the median stays realistic. Report both when values are very uneven.

## Pivot tables: summaries in seconds
A **pivot table** groups and summarises data without writing formulas. Select your tidy table, then choose **Insert → Pivot table**.
1. Drag **Category** into **Rows**.
2. Drag **Revenue** into **Values** (set to SUM).
3. Optionally drag **Month** into **Columns** to compare months.

In seconds you get revenue per category per month. Change the summary to COUNT or AVERAGE to answer other questions.

> Example: A tuition centre owner had a year of fee records. A pivot table with Course in rows, Month in columns and Fees in values showed that the spoken English batch grew every month while one maths batch shrank. She moved a teacher's hours to the growing batch — a decision based on data, not guesswork.

## Choosing the right chart
| Question | Best chart |
|---|---|
| Compare categories (sales by product) | Bar or column chart |
| Show change over time (monthly revenue) | Line chart |
| Show parts of a whole (share of expenses) | Bar chart; a pie chart only with a few slices |
| Show the relationship between two numbers (ad spend vs sales) | Scatter plot |
| Show how values are spread (distribution of marks) | Histogram |

## Honest, clear charts
1. **Start bar charts at zero.** Cutting the axis makes small differences look huge.
2. **One message per chart:** write a title that states the insight — "Stationery brought 45% of January revenue" — not just "Sales chart".
3. **Label axes and units** (₹, %, months).
4. **Remove clutter:** no 3D effects, heavy gridlines or unnecessary colours. Use one highlight colour for what matters.
5. **Do not cherry-pick:** show the full relevant period, not only the months that support your story.

## Correlation is not causation
If ice cream sales and fan sales rise together, it does not mean one causes the other — summer heat drives both. When you find a relationship between two variables, look for other explanations before claiming cause and effect.

## Presenting insights
A good finding has three parts:
1. **What:** "Weekend sales were 38% higher than weekday sales in Q1."
2. **So what:** "Most of the difference came from snacks and drinks."
3. **Now what:** "Consider increasing snack stock and staff on weekends."

Keep it short, lead with the most important insight and mention any limitations of the data.

## Practical exercise
1. In your dataset from Chapter 1, add a Revenue (or amount) column with a formula.
2. Calculate the total, average, median, minimum and maximum.
3. Use COUNTIF and SUMIF for one category.
4. Create a pivot table that summarises your data by category (and month if available).
5. Create one bar chart and one line chart with clear insight titles and labelled axes.
6. Write three insights using What, So what, Now what.

> Common mistake: Typing numbers directly into formulas, such as `=450+320+780`. If the data changes, the result is wrong. Always refer to cells.

> Expert tip: Before sharing, recheck a few results by hand or with a different method (for example, compare a pivot table total with a SUM formula). Matching numbers build confidence that your analysis is right.

## Summary
Formulas start with `=` and refer to cells and ranges; SUM, AVERAGE, MEDIAN, MIN, MAX, COUNT, COUNTIF, SUMIF and IF answer most everyday questions, with `$` making references absolute. Median is more representative when values are uneven. Pivot tables summarise data by groups in seconds. Choose charts by question, keep them honest and clear, avoid confusing correlation with causation, and present insights as what, so what and now what.

## Key points to remember
- `=` starts every formula; refer to cells, not typed numbers
- SUMIF and COUNTIF answer "how much / how many for this group"
- Median resists extreme values
- Pivot table: rows, columns, values
- Bar charts start at zero; titles state the insight

## Practice questions
1. Write a formula to add revenue in F2:F200 only for the category "Home" in column C.
2. When is the median more useful than the average?
3. Which chart would you use to show monthly revenue over a year, and why?

## Quiz
Q: Which formula adds the values in cells F2 to F50?
- =ADD(F2:F50)
* =SUM(F2:F50)
- =TOTAL(F2-F50)
- SUM F2 to F50
> SUM adds all numbers in a range.
Q: Which formula counts how many times "Stationery" appears in C2:C100?
* =COUNTIF(C2:C100,"Stationery")
- =SUM(C2:C100)
- =AVERAGE("Stationery")
- =MAX(C2:C100)
> COUNTIF counts cells that meet a condition.
Q: Most sales are ₹200–₹500, but one is ₹50,000. Which measure best shows a typical sale?
- The average
* The median
- The maximum
- The sum
> The median is not pulled up by a single extreme value.
Q: Which chart is best for showing change over time?
- Pie chart
* Line chart
- Scatter plot
- A table of random numbers
> Line charts show trends across time periods.
Q: Why should bar charts usually start at zero?
- It looks more colourful
* Starting elsewhere exaggerates differences and can mislead
- Spreadsheets require it
- Zero is a lucky number
> A cut axis makes small differences look much larger than they are.
Q: What does a pivot table do?
- Rotates the computer screen
* Groups and summarises data, such as totals by category, without writing formulas
- Deletes duplicates automatically
- Changes text to numbers
> Pivot tables quickly summarise data by groups.
