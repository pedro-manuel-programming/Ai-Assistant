import asyncio
import json
import sys

from playwright.async_api import async_playwright


USER_AGENT = (
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
)


async def main(url, timeout_seconds):
    timeout_ms = timeout_seconds * 1000
    async with async_playwright() as playwright:
        browser = await playwright.chromium.launch(
            headless=True,
            args=["--no-sandbox", "--disable-dev-shm-usage"],
        )
        context = await browser.new_context(
            user_agent=USER_AGENT,
            viewport={"width": 1440, "height": 1000},
            locale="en-US",
        )
        page = await context.new_page()
        response = await page.goto(url, wait_until="domcontentloaded", timeout=timeout_ms)
        await page.wait_for_timeout(min(2000, timeout_ms))
        print(json.dumps({
            "title": await page.title(),
            "html": await page.content(),
            "text": await page.locator("body").inner_text(timeout=timeout_ms),
            "statusCode": response.status if response else 200,
            "finalUrl": page.url,
        }))
        await browser.close()


asyncio.run(main(sys.argv[1], int(sys.argv[2])))
