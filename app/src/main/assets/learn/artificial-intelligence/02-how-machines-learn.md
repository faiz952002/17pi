part: 1
title: How Machines Learn from Data
minutes: 18
---
## Learning objectives
- Describe the steps of training a machine learning model
- Explain training data, features, labels and predictions
- Understand why data quality matters
- Know the basic idea behind large language models and chatbots

## The learning recipe
Most machine learning follows the same basic recipe:

1. **Collect data:** examples related to the problem — for instance, photos of fruit with their names.
2. **Prepare the data:** clean it, remove errors and duplicates, and check it represents the real world fairly.
3. **Train a model:** the computer adjusts millions of internal numbers so that its guesses match the examples as closely as possible.
4. **Test the model:** check it on new examples it has never seen, to measure how well it really works.
5. **Use and monitor:** put it to work, watch for mistakes, and update it when the world changes.

## Features, labels and predictions
| Word | Meaning | House-price example |
|---|---|---|
| Features | The information the model looks at | Size, location, number of rooms, age of building |
| Label | The correct answer in the training examples | The actual selling price |
| Model | The learned pattern that connects features to labels | A formula learned from thousands of past sales |
| Prediction | The model's answer for a new case | Estimated price of a house just listed |

When the training examples include the correct answers (labels), this is called **supervised learning**. When the computer looks for groups or patterns without labels — for example grouping customers with similar shopping habits — this is called **unsupervised learning**.

> Example: A farmer's app is trained on thousands of leaf photos labelled "healthy" or with a disease name. Shown a new leaf photo, it predicts the most likely label. An agricultural expert should still confirm serious cases.

## Why the test step matters
A model can **memorise** its training examples instead of learning the general pattern — like a student who memorises answers to last year's paper and fails when the questions change. This problem is called **overfitting**. Testing on unseen data shows whether the model truly learned. A model that scores 99% on its training data but 60% on new data is not reliable.

## Garbage in, garbage out
A model is only as good as its data. If a face-recognition system is trained mostly on photos of one group of people, it may work worse for others. If house-price data comes only from big cities, predictions for villages will be poor. Good teams check where data came from, whether it is balanced, and whether people agreed to its use.

> Hindi: Model wahi seekhta hai jo data mein hota hai. Agar data galat ya ek-tarfa hai, to model ke jawab bhi galat ya ek-tarfa honge.

## How chatbots work (the big idea)
AI chat tools are built on **large language models (LLMs)**. During training, an LLM reads a huge amount of text and learns to predict which word (more precisely, which small piece of text called a token) is likely to come next. By repeating this prediction many times, it can produce whole answers. Further training with human feedback helps make answers more helpful and safer.

This explains both the strength and the weakness of chatbots. They are excellent at producing fluent, well-organised language. But predicting likely words is not the same as checking facts, so they can produce statements that sound right and are false. Some tools can search the web or cite sources, which helps, but you should still verify.

## Writing better prompts
A **prompt** is your instruction to an AI tool. Clear prompts get better answers. A useful pattern:

1. **Role or context:** "I am a first-year commerce student."
2. **Task:** "Explain compound interest."
3. **Format:** "In 5 bullet points with one numerical example."
4. **Constraints:** "Use simple English; avoid jargon."

> Example: Vague: "Tell me about budgets." Clear: "I earn ₹18,000 a month and live in a shared flat. Suggest a simple monthly budget in a table with rent, food, travel, savings and other costs, and explain each line in one sentence."

## Using AI responsibly
- Do not paste passwords, ID numbers, bank details or private information about others into AI tools.
- Check facts, numbers and references before relying on them.
- Follow your school's or employer's rules on AI use; say when you used AI if required.
- Use AI to help you learn and think, not to replace your own understanding.

## Practical exercise
1. Choose a problem (for example, predicting whether a customer will repay a loan). List four features and the label.
2. Write one vague prompt and one clear prompt for the same task using the four-part pattern. If you have access to an AI tool, compare the answers.
3. Name one way the data for your problem could be unbalanced.

> Common mistake: Believing a high training score means a model is good. Only performance on new, unseen data tells you that.

> Expert tip: Ask an AI tool to show its reasoning or list its assumptions, then check each one. This makes mistakes easier to spot.

## Summary
Machine learning collects and prepares data, trains a model to connect features to labels, tests it on unseen data and monitors it in use. Overfitting and poor data quality are common problems. Chatbots are built on large language models that predict likely text, which makes them fluent but not automatically accurate. Clear prompts and careful checking make AI genuinely useful.

## Key points to remember
- Collect → prepare → train → test → monitor
- Features are inputs; labels are correct answers; predictions are outputs
- Overfitting = memorising instead of learning
- Garbage in, garbage out
- LLMs predict likely text; always verify important facts

## Practice questions
1. What is overfitting, and how do we detect it?
2. What is the difference between supervised and unsupervised learning?
3. Rewrite this prompt to make it clearer: "Help me with my CV."

## Quiz
Q: In a model that predicts house prices, what is the label?
- The number of rooms
- The location
* The actual selling price in the training examples
- The computer's memory
> The label is the correct answer the model learns to predict.
Q: Why is a model tested on data it has never seen?
* To check it learned the general pattern and did not just memorise
- To make training faster
- To delete old data
- Testing is not needed
> Only unseen data shows real performance and reveals overfitting.
Q: What does "garbage in, garbage out" mean?
- Computers need regular cleaning
* Poor or biased data leads to poor or biased results
- Old files should be deleted
- AI cannot process images
> A model can only be as good as the data it learns from.
Q: What does a large language model mainly learn during training?
- To search the internet
* To predict likely next pieces of text
- To calculate taxes exactly
- To store every web page word for word
> LLMs learn to predict text, which makes them fluent but not automatically factual.
Q: Which prompt is likely to give the most useful answer?
- "Budget"
- "Tell me stuff about money"
* "I earn ₹18,000 a month. Suggest a monthly budget in a table with five categories and explain each in one sentence."
- "Help"
> Context, task, format and constraints make prompts clear.
Q: Which information should you NOT paste into an AI chat tool?
- A general question about photosynthesis
* Your bank account number and passwords
- A request to explain a maths formula
- A sentence to check for grammar
> Never share passwords, ID or bank details with AI tools.
