part: 1
title: The Analysis Process and Clean Data
minutes: 18
---
## Learning objectives
- Follow the data analysis process from question to sharing results
- Understand types of data
- Organise data correctly in a spreadsheet table
- Clean data: remove duplicates, fix errors and handle missing values

## Start with a question
Analysis without a question is just looking at numbers. A good analysis begins with a clear, specific question:
- Vague: "Look at our sales data."
- Clear: "Which three products brought the most revenue last quarter, and did weekend sales differ from weekday sales?"

## The data analysis process
1. **Ask:** define the question and who will use the answer.
2. **Collect:** gather the relevant data (from records, surveys, apps or public sources).
3. **Clean:** fix errors, remove duplicates and handle missing values.
4. **Analyse:** calculate, compare, find patterns.
5. **Share:** present findings clearly with charts and recommendations.

Analysts often say that cleaning and preparing data takes much of the total time — and it matters, because wrong data gives wrong answers.

## Types of data
| Type | Description | Examples |
|---|---|---|
| Numerical (quantitative) | Numbers you can calculate with | Price, quantity, age, marks |
| Categorical (qualitative) | Groups or labels | Product category, city, gender, payment method |
| Date and time | Points in time | Order date, time of visit |
| Text | Free-form words | Customer comments |

Knowing the type tells you what you can do: you can average prices, but not cities; you can count categories and compare groups.

> Hindi: Sankhya wale data (jaise keemat) par jod-ghata ho sakta hai, lekin shreni wale data (jaise shehar ka naam) ko gin kar ya samooh bana kar samjha jaata hai.

## Organising a proper table
Most analysis tools expect **tidy data**:
1. **One row per record** (one order, one student, one expense).
2. **One column per variable** (Date, Product, Quantity, Price).
3. **One header row** with clear names, no merged cells.
4. **One type of value per column** — numbers only in number columns, dates in a consistent format.
5. **No totals or blank rows inside the data**; calculate totals separately.

| Date | Product | Category | Quantity | Unit price (₹) |
|---|---|---|---|---|
| 2026-01-03 | Notebook | Stationery | 3 | 40 |
| 2026-01-03 | Pen pack | Stationery | 2 | 60 |
| 2026-01-04 | Water bottle | Home | 1 | 250 |

> Example: Rekha kept her shop sales in a sheet where each day was a block with merged cells, colours and subtotals in between. She could not sort or summarise anything. After she rebuilt it as one row per sale with consistent columns, she could find her best-selling products in minutes.

## Cleaning data
Real data is messy. Common problems and fixes:

| Problem | Example | Fix |
|---|---|---|
| Duplicates | The same order entered twice | Use the "Remove duplicates" tool after checking |
| Inconsistent labels | "Delhi", "delhi", "New Delhi " | Standardise with find-and-replace, TRIM (removes extra spaces), UPPER/LOWER/PROPER |
| Wrong types | Numbers stored as text ("1,200 Rs") | Remove symbols; convert to numbers |
| Mixed date formats | 03/01/2026 and 2026-01-03 | Convert all to one format |
| Missing values | Blank price | Find the correct value, mark as missing, or exclude carefully — and note what you did |
| Outliers | A sale of 10,000 notebooks | Check whether it is real or a typing error before deciding |

**Always keep the original data** untouched in a separate sheet or file, and clean a copy. Write down every cleaning step so others (and future you) can trust and repeat the work.

## Sorting and filtering
- **Sort** puts rows in order, for example highest sales first. Select the whole table before sorting, so rows stay together.
- **Filter** shows only rows that match a condition, for example only "Stationery" or only January. Filtering hides rows temporarily without deleting them.

## Practical exercise
1. Create a sheet of at least 20 rows of your own data (expenses, sales or study hours), following the tidy-data rules.
2. Add three deliberate problems — a duplicate, an extra space in a label and a number typed as text — then find and fix them.
3. Sort the data by amount, highest first, and filter to show only one category.
4. Write two specific questions your data could answer.

> Common mistake: Sorting only one column instead of the whole table. This scrambles the data, because values in that column no longer match their rows.

> Expert tip: Freeze the header row (View → Freeze) so column names stay visible while you scroll through long datasets.

## Summary
Analysis starts with a clear question and follows five steps: ask, collect, clean, analyse and share. Recognise numerical, categorical, date and text data. Organise data tidily: one row per record, one column per variable, one header row and consistent types. Clean duplicates, inconsistent labels, wrong types, mixed dates, missing values and outliers on a copy, documenting each step. Sort and filter carefully.

## Key points to remember
- Question first
- Ask → collect → clean → analyse → share
- Tidy data: one row per record, one column per variable
- Clean a copy; keep the original; note every step
- Select the whole table before sorting

## Practice questions
1. Rewrite "analyse our website data" as a clear question.
2. Which type of data is each: city, price, order date, customer comment?
3. Why should you keep the original data before cleaning?

## Quiz
Q: What should a data analysis begin with?
- Making charts
* A clear, specific question
- Deleting old data
- Buying software
> A clear question guides which data to use and how to analyse it.
Q: In tidy data, what does each row represent?
* One record, such as one order or one student
- One day's total only
- A random group of values
- A chart
> One row per record makes sorting and summarising reliable.
Q: "Delhi", "delhi" and "Delhi " appear in the same column. What is the problem?
- Missing values
- Too many rows
* Inconsistent labels that will be counted as different categories
- Outliers
> Standardise text so identical categories group together.
Q: Which data type can you calculate an average for?
- City names
- Payment method
* Unit price
- Product category
> Averages apply to numerical data.
Q: Why should you select the whole table before sorting?
- To make it colourful
* So each row's values stay together and the data is not scrambled
- Sorting only works on one cell
- To delete duplicates automatically
> Sorting one column alone breaks the link between values in a row.
Q: What is a good rule when cleaning data?
- Edit the original file directly and keep no record
* Work on a copy, keep the original and document each step
- Delete every row with any blank
- Change outliers without checking
> Copies and notes make your work safe and trustworthy.
