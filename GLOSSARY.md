# Glossary

The domain terms of the Documentation Application, as the code uses them.

## Highlight

A first-level list item of the Highlights field of a documentation page or a landing page.

- It links to the page it highlights, its **highlighted page**.
- Its nested list items are its descriptions, not highlights.
- It's described by the **summary** of its highlighted page, when that page has one.
- Read by `DocumentationHighlights`, for both the display and the documentation check.

## Highlighted page

The page that a **highlight** links to.

- It's the target of the first link to a page in the highlight.
- Only the first link of each block of the highlight is considered: a page link after a URL in the same bold text isn't found.
- An external URL isn't a highlighted page.
- A link to a section of the current page isn't one either.
- A highlight without a link to a page has no highlighted page, and the documentation check reports it.

## Summary

The description of a documentation page: the `summary` property of its `DocApp.Code.DocumentationClass` object.

- It's one plain-text sentence saying what the page gives beyond its title.
- It's displayed at the top of the page, set apart from the content.
- It describes the page wherever the page is highlighted.
- Read by `DocumentationSummaries`.
