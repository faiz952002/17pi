# Photos

The Personal Development section shows a photo on its header and on each card (`app/src/main/res/drawable-nodpi/`). A card
whose photo file is missing shows its own colours and icon instead. All are real photographs from Wikimedia Commons with a
free licence, cropped and resized to WebP (cards 800 × 600, header 1200 × 600). The cropped files are shared under the same
licence as the original. The credit is shown under the cards (`PHOTO_CREDITS` in `GrowthScreens.kt`).

| File | Shows | Source | Author | Licence |
|---|---|---|---|---|
| `pd_header.webp` | Badshahi Mosque, Lahore, at dusk | [Badshahi Mosque - a view.jpg](https://commons.wikimedia.org/wiki/File:Badshahi_Mosque_-_a_view.jpg) | Jugni | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0) |
| `pd_learn.webp` | A student studying at a desk by a window | [Student studying Honduras.jpg](https://commons.wikimedia.org/wiki/File:Student_studying_Honduras.jpg) | Oa.coello | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0) |
| `pd_goals.webp` | Arrows in an archery target | [Archery Arrows Target WA 122cm.jpg](https://commons.wikimedia.org/wiki/File:Archery_Arrows_Target_WA_122cm.jpg) | Wacky1976 | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0) |
| `pd_mind.webp` | Three people meditating on grass in a garden | [Man-3224891.jpg](https://commons.wikimedia.org/wiki/File:Man-3224891.jpg) | SadahamYathra | [CC0](https://creativecommons.org/publicdomain/zero/1.0/) |
| `pd_productivity.webp` | Laptop, coffee, pencils and notes on a wooden desk | [Laptop and coffee on a desk.jpg](https://commons.wikimedia.org/wiki/File:Laptop_and_coffee_on_a_desk.jpg) | Lauren Mancke | [CC0](https://creativecommons.org/publicdomain/zero/1.0/) |

How they were found: `tools/photo-candidates.py` (run by `.github/workflows/photo-candidates.yml` on the branch
`photos-candidates`) searched Commons for photos with free licences only; each photo was then chosen by hand.
Rules for new photos: real photographs only (no illustrations, 3D renders or AI images), one photo per card and never the
same one twice, a free licence, WebP under 150 KB, and a row in this table.
