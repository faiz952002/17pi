part: 1
title: Your First Web Page with HTML and CSS
minutes: 22
---
## Learning objectives
- Set up a code editor and create an HTML file
- Use the basic structure of an HTML document
- Add headings, paragraphs, lists, links and images
- Style the page with CSS and make it readable on phones

## Setting up
1. Install a free code editor such as **Visual Studio Code**.
2. Create a folder on your computer called `my-site`.
3. In the editor, open that folder and create a file called `index.html`. The name `index.html` matters: web servers show it by default as the home page.
4. To view your page, double-click `index.html` and it will open in your browser. After each change, save the file and refresh the browser.

## The skeleton of every HTML page
HTML uses **tags** written in angle brackets. Most tags come in pairs: an opening tag `<p>` and a closing tag `</p>`, with content between them. Type this into `index.html`:

```
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Priya's Bakery</title>
  <link rel="stylesheet" href="style.css">
</head>
<body>
  <h1>Priya's Bakery</h1>
  <p>Fresh bread and cakes, baked every morning.</p>
</body>
</html>
```

- `<head>` holds information about the page: the title in the browser tab, the character set, and a link to the CSS file.
- The **viewport** line tells phones to show the page at the right width. Without it, pages look tiny on mobiles.
- `<body>` holds everything visitors see.

## Essential content tags
| Tag | Purpose |
|---|---|
| `<h1>` to `<h6>` | Headings, from most to least important. Use one `<h1>` per page. |
| `<p>` | A paragraph of text |
| `<a href="...">` | A link to another page or site |
| `<img src="..." alt="...">` | An image; `alt` describes it for screen readers and when it fails to load |
| `<ul>` and `<li>` | A bulleted list and its items (`<ol>` for numbered lists) |
| `<header>`, `<main>`, `<section>`, `<footer>` | Meaningful page areas |

Add this inside `<body>` after the paragraph:

```
<section>
  <h2>Our specials</h2>
  <ul>
    <li>Whole-wheat bread</li>
    <li>Chocolate cake</li>
    <li>Fruit cookies</li>
  </ul>
  <img src="cake.jpg" alt="A chocolate cake on a white plate" width="300">
  <p><a href="mailto:hello@example.com">Email us to order</a></p>
</section>
```

Put any photo you own in the same folder and name it `cake.jpg`.

> Common mistake: Forgetting to close tags or closing them in the wrong order. `<p><a href="#">Link</p></a>` is wrong; tags must close in reverse order: `<p><a href="#">Link</a></p>`.

## Adding style with CSS
Create a file called `style.css` in the same folder. CSS rules have a **selector** (which elements) and **declarations** (what to change):

```
body {
  font-family: Arial, sans-serif;
  max-width: 720px;
  margin: 0 auto;
  padding: 16px;
  line-height: 1.6;
  color: #222222;
  background: #fffaf3;
}
h1 { color: #b45309; }
img { max-width: 100%; height: auto; border-radius: 12px; }
a { color: #1a73e8; }
```

- `max-width` and `margin: 0 auto` keep text at a comfortable reading width and centre it.
- `line-height: 1.6` adds space between lines, which makes text easier to read.
- `img { max-width: 100% }` stops images from overflowing small phone screens.

## The box model
Every element is a rectangular box with four layers: **content**, **padding** (space inside the border), **border**, and **margin** (space outside the border). Understanding this explains most spacing problems. Use developer tools: when you hover over an element, the browser shows its padding and margin in colour.

> Hindi: Har element ek dabba (box) hai — andar content, phir padding, phir border, aur bahar margin. Spacing ki zyaadatar dikkatein isi se samajh aati hain.

## Testing on a phone-sized screen
Open developer tools and click the **device toolbar** icon (a small phone and tablet symbol). Choose a phone size and check that text is readable, nothing overflows sideways and links are easy to tap.

> Example: Ravi built a page for his uncle's tailoring shop. On his laptop it looked fine, but on a phone the photo stretched past the screen. Adding `img { max-width: 100%; height: auto; }` fixed it in one line.

## Practical exercise
1. Build the bakery page above, or a page about yourself, with an `h1`, two `h2` sections, a list, an image with alt text and one link.
2. Create `style.css` and change the background colour, heading colour and font.
3. Check the page in device toolbar at a phone size and fix anything that overflows.
4. Validate your HTML with the free W3C validator (search for "W3C markup validation service") and fix any errors it reports.

> Expert tip: Write the HTML structure first without any CSS. If the page makes sense as plain content, it will be accessible and easy to style.

## Summary
An HTML page has a head (information about the page) and a body (visible content). Tags such as headings, paragraphs, lists, links and images build the structure. CSS, linked from the head, styles the page with selectors and declarations. The viewport tag, max-width images and testing at phone sizes make pages mobile-friendly.

## Key points to remember
- Save as index.html; refresh the browser after each change
- Tags open and close in reverse order
- Always give images meaningful alt text
- CSS = selector + declarations; link it with `<link rel="stylesheet">`
- Every element is a box: content, padding, border, margin

## Practice questions
1. What is the purpose of the viewport meta tag?
2. Why should every image have alt text?
3. What is the difference between padding and margin?

## Quiz
Q: What should the home page file of a simple website usually be called?
- home.css
* index.html
- main.txt
- start.jpg
> Web servers show index.html by default.
Q: Which tag creates a link?
- <img>
- <ul>
* <a href="...">
- <h1>
> The anchor tag with an href creates a hyperlink.
Q: What is the alt attribute on an image for?
- It makes the image larger
* It describes the image for screen readers and when the image cannot load
- It changes the image colour
- It links to another page
> Alt text makes images accessible and useful even when they fail to load.
Q: Which CSS rule stops images overflowing small screens?
* img { max-width: 100%; height: auto; }
- img { color: red; }
- body { font-family: Arial; }
- h1 { margin: 0; }
> max-width: 100% keeps images within their container.
Q: In the box model, what is padding?
- Space outside the border
* Space between the content and the border
- The colour of the text
- The page title
> Padding is inside the border; margin is outside it.
Q: Which line correctly nests these tags?
- <p><a href="#">Link</p></a>
* <p><a href="#">Link</a></p>
- <a><p href="#">Link</a></p>
- </p><a href="#">Link<p></a>
> Tags close in reverse order of opening.
