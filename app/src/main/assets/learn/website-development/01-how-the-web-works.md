part: 1
title: How the Web Works
minutes: 15
---
## Learning objectives
- Explain what happens when you type a web address
- Understand browsers, servers, URLs, domains and hosting
- Know the roles of HTML, CSS and JavaScript
- Use the browser's developer tools to look inside a page

## The internet and the web are different
The **internet** is the worldwide network of connected computers — the roads. The **World Wide Web** is one service that runs on those roads: pages linked together and opened in a browser. Email, video calls and online games also use the internet, but they are not "the web".

## What happens when you visit a website
Imagine you type `www.example.com` into your browser and press Enter:

1. **DNS lookup:** your computer asks a Domain Name System server, "What is the address of example.com?" DNS works like the contacts app on your phone: it turns a name into a number called an **IP address**.
2. **Request:** your browser sends a request to the **server** (a computer that stores the website) at that IP address, asking for the page.
3. **Response:** the server sends back files — mainly HTML, CSS, JavaScript and images.
4. **Rendering:** your browser reads these files and draws the page on your screen.

All this usually takes less than a second. The rules for this request and response are called **HTTP**; the secure version, **HTTPS**, encrypts the data so others on the network cannot read it. That is why you see a padlock icon on secure sites.

> Example: Ordering food by phone is similar. You look up the restaurant's number (DNS), call and order (request), receive the food (response), and arrange it on your plate (rendering).

## URLs, domains and hosting
A **URL** is the full address of a page, for example `https://www.example.com/about.html`.

| Part | Meaning |
|---|---|
| https:// | The protocol (secure HTTP) |
| www.example.com | The domain name |
| /about.html | The path to a particular page |

To have your own website you usually need a **domain name** (rented yearly from a registrar) and **hosting** (space on a server where your files live). Free hosting exists for simple sites, which is perfect for learning.

## The three languages of the web
| Language | Role | House comparison |
|---|---|---|
| HTML | Structure and content: headings, text, images, links | The walls and rooms |
| CSS | Presentation: colours, fonts, spacing, layout | Paint, furniture and decoration |
| JavaScript | Behaviour: menus, forms, interactive features | Electricity and switches |

You can build a complete, useful website with only HTML and CSS. JavaScript adds interactivity when needed.

> Hindi: HTML ghar ki deewarein hai, CSS rang aur sajawat hai, aur JavaScript bijli ke switch jaise hai jo cheezon ko chalate hain.

## Front end and back end
The **front end** is everything the visitor sees and uses in the browser (HTML, CSS, JavaScript). The **back end** runs on the server: it stores data in databases, handles logins and processes payments. Web developers often specialise in one side; "full-stack" developers work on both. This course focuses on the front end first, because it is where every web developer starts.

## Looking inside any web page
Every desktop browser includes **developer tools**. In Chrome, Edge or Firefox, right-click on a page and choose **Inspect** (or press F12). You will see the page's HTML and the CSS rules applied to each part. You can even change text and colours temporarily — the changes disappear when you reload, so you cannot break anything.

## Practical exercise
1. Open any news website, right-click a headline and choose **Inspect**. Find the HTML tag around the headline (it is often `h1`, `h2` or `h3`).
2. In developer tools, double-click the headline text and change it. Take note that it changes only on your screen; reload to restore it.
3. Look at the address bar of three websites. Write down the protocol, domain and path for each.
4. Find the padlock icon and explain in one sentence what HTTPS protects.

> Common mistake: Thinking a website is "inside" the browser. The browser only displays files it downloads from a server somewhere else.

> Expert tip: Use developer tools from day one. Professional developers spend a large part of their time inspecting and testing pages this way.

## Summary
The web runs on the internet. When you visit a site, DNS finds the server's address, the browser requests files over HTTP or HTTPS, and then renders them. A URL contains the protocol, domain and path. Websites are built with HTML (structure), CSS (design) and JavaScript (behaviour), and you can inspect any page with developer tools.

## Key points to remember
- Internet = network; web = linked pages on that network
- DNS turns domain names into IP addresses
- HTTPS encrypts data between browser and server
- HTML = structure, CSS = design, JavaScript = behaviour
- Right-click → Inspect to see how any page is built

## Practice questions
1. Describe the four steps from typing a URL to seeing a page.
2. What is the difference between a domain name and hosting?
3. What is the difference between front end and back end?

## Quiz
Q: What does DNS do?
- Designs web pages
* Turns domain names into IP addresses
- Stores your passwords
- Speeds up your keyboard
> DNS works like a phone book for the internet.
Q: Which language controls the colours and layout of a web page?
- HTML
* CSS
- DNS
- HTTP
> CSS handles presentation: colours, fonts, spacing and layout.
Q: What does the padlock and https:// show?
* The connection between your browser and the site is encrypted
- The website is free
- The website has no adverts
- The site was made with JavaScript
> HTTPS encrypts data in transit, protecting it from others on the network.
Q: In https://www.example.com/contact.html, what is "/contact.html"?
- The protocol
- The domain
* The path to a page
- The server's password
> The path identifies a particular page or file on the site.
Q: What is a web server?
- A person who serves food online
* A computer that stores website files and sends them to browsers
- A browser extension
- A type of keyboard
> Servers respond to browser requests by sending the site's files.
Q: Which tool lets you see the HTML and CSS of any page in your browser?
- The print preview
* Developer tools (right-click → Inspect)
- The download manager
- The history page
> Developer tools show and let you experiment with a page's code.
