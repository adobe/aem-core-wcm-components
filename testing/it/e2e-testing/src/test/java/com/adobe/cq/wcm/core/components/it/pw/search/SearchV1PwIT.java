/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
 ~ Copyright 2026 Adobe
 ~
 ~ Licensed under the Apache License, Version 2.0 (the "License");
 ~ you may not use this file except in compliance with the License.
 ~ You may obtain a copy of the License at
 ~
 ~     http://www.apache.org/licenses/LICENSE-2.0
 ~
 ~ Unless required by applicable law or agreed to in writing, software
 ~ distributed under the License is distributed on an "AS IS" BASIS,
 ~ WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 ~ See the License for the specific language governing permissions and
 ~ limitations under the License.
 ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
package com.adobe.cq.wcm.core.components.it.pw.search;

import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.adobe.cq.wcm.core.components.it.pw.ComponentPwBaseTest;
import com.adobe.cq.wcm.core.components.it.util.Commons;
import com.microsoft.playwright.Locator;

import static com.adobe.cq.wcm.core.components.it.util.Commons.RT_SEARCH_V1;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("playwright-group3")
public class SearchV1PwIT extends ComponentPwBaseTest {

    protected String searchResourceType() {
        return RT_SEARCH_V1;
    }

    protected String searchClientlib() {
        return Commons.CLIENTLIBS_SEARCH_V1;
    }

    protected String searchPath;
    protected String searchRoot;
    protected String searchPage;

    protected String createSearch() throws Exception {
        searchRoot = authorClient.createPage("search-root", "Parent Page 1", rootPage, defaultPageTemplate).getSlingPath();
        for (int i = 0; i < 20; i++) {
            String child = authorClient.createPage("page" + i, "Page " + i, searchRoot, defaultPageTemplate).getSlingPath();
            authorClient.setPageProperty(child, "jcr:title", "Page " + i, 200);
        }
        searchPage = authorClient.createPage("page_1_1", "Page 1.1", searchRoot, defaultPageTemplate).getSlingPath();
        authorClient.setPageProperty(searchPage, "jcr:title", "Page 1.1", 200);
        String nested = authorClient.createPage("page_1_1_1", "Page 1.1.1", searchPage, defaultPageTemplate).getSlingPath();
        authorClient.setPageProperty(nested, "jcr:title", "Page 1.1.1", 200);
        authorClient.createPage("page_1_1_2", "Page 1.1.2", searchPage, defaultPageTemplate);
        authorClient.createPage("page_1_1_3", "Page 1.1.3", searchPage, defaultPageTemplate);

        createPagePolicy(Map.of("clientlibs", searchClientlib()));
        searchPath = Commons.addComponentWithRetry(authorClient, searchResourceType(),
            searchPage + Commons.relParentCompPath, "search");
        testPage = searchRoot;
        openEditor(searchPage);
        page.navigate(baseUrl + searchPage + ".html");
        return searchPath;
    }

    private Locator searchInput() {
        return page.locator(".cmp-search__input");
    }

    private Locator results() {
        return page.locator(".cmp-search__results");
    }

    protected void query(String value) {
        searchInput().fill(value);
    }

    @Test
    public void testDefaultConfiguration() throws Exception {
        createSearch();
        query("Page 1.1.1");
        assertThat(results()).isVisible();
        assertThat(results()).containsText("Page 1.1.1");
        assertThat(results().locator(".cmp-search__item[href$='" + searchPage + "/page_1_1_1.html']")).isVisible();
    }

    @Test
    public void testChangeSearchRoot() throws Exception {
        createSearch();
        openEditor(searchPage);
        openEditDialog(searchPath);
        selectAutocomplete("[name='./searchRoot']", searchRoot);
        saveDialog();
        page.navigate(baseUrl + searchPage + ".html");
        query("Page 1");
        assertThat(results()).not().containsText("Parent Page 1");
        assertThat(page.locator(".cmp-search__item[href$='" + searchRoot + ".html']")).hasCount(0);
    }

    @Test
    public void testClearButton() throws Exception {
        createSearch();
        // without a theme the clear button has no box, so its state is checked via aria-hidden
        Locator clear = page.locator(".cmp-search__clear");
        assertThat(clear).not().hasAttribute("aria-hidden", "false");
        query("Page");
        assertThat(clear).hasAttribute("aria-hidden", "false");
        clear.dispatchEvent("click");
        assertThat(searchInput()).hasValue("");
        assertThat(clear).hasAttribute("aria-hidden", "true");
        assertThat(results()).isHidden();
    }

    /**
     * SITES-55399: the clear button must show a visible focus indicator (WCAG 2.4.7) when reached with the keyboard.
     * The button can have no box of its own (it only wraps an absolutely positioned icon), in which case the browser's
     * default focus ring has nothing to draw on. The indicator is therefore measured on the first of the button or its
     * icon that is actually rendered, and must be an explicit outline of at least 2px.
     */
    @Test
    public void testClearButtonFocusIndicator() throws Exception {
        createSearch();
        query("Page");
        Locator clear = page.locator(".cmp-search__clear");
        assertThat(clear).hasAttribute("aria-hidden", "false");
        searchInput().press("Tab");
        assertThat(clear).isFocused();
        assertTrue((Boolean) clear.evaluate("el => el.matches(':focus-visible')"));
        Number outlineWidth = (Number) clear.evaluate("el => {"
            + "  const candidates = [el, el.querySelector('.cmp-search__clear-icon')];"
            + "  for (const c of candidates) {"
            + "    if (!c) { continue; }"
            + "    const box = c.getBoundingClientRect();"
            + "    if (box.width === 0 || box.height === 0) { continue; }"
            + "    const style = getComputedStyle(c);"
            + "    if (style.outlineStyle === 'none' || style.outlineStyle === 'hidden') { return 0; }"
            + "    return parseFloat(style.outlineWidth);"
            + "  }"
            + "  return 0;"
            + "}");
        assertTrue(outlineWidth.doubleValue() >= 2,
            "the focused clear button must show an outline of at least 2px, but the outline width was " + outlineWidth);
    }

    @Test
    public void testKeyEnterInput() throws Exception {
        createSearch();
        query("Page");
        searchInput().press("Enter");
        assertTrue(page.url().contains("page_1_1"));
        assertThat(searchInput()).hasValue("Page");
    }

    @Test
    public void testOutsideClick() throws Exception {
        createSearch();
        assertThat(page.locator(".cmp-search__clear")).not().hasAttribute("aria-hidden", "false");
        query("Page");
        assertThat(page.locator(".cmp-search__clear")).hasAttribute("aria-hidden", "false");
        assertThat(results()).isVisible();
        page.locator("body").evaluate("b => b.click()");
        assertThat(results()).isHidden();
    }

    @Test
    public void testMark() throws Exception {
        createSearch();
        query("Page");
        assertThat(results().locator(".cmp-search__item-mark").first()).isVisible();
        assertThat(results().locator(".cmp-search__item-mark").first()).containsText("Page");
    }

    @Test
    public void testMinLength() throws Exception {
        createSearch();
        createComponentPolicy(searchResourceType().substring(searchResourceType().lastIndexOf("/")),
            Map.of("searchTermMinimumLength", "5"));
        reloadEditor();
        page.navigate(baseUrl + searchPage + ".html");
        query("Page");
        assertThat(results().locator(".cmp-search__item")).hasCount(0);
        query("Page ");
        assertThat(results().locator(".cmp-search__item")).not().hasCount(0);
    }

    @Test
    public void testResultsSize() throws Exception {
        createSearch();
        createComponentPolicy(searchResourceType().substring(searchResourceType().lastIndexOf("/")),
            Map.of("resultsSize", "2"));
        reloadEditor();
        page.navigate(baseUrl + searchPage + ".html");
        query("Page");
        assertThat(results().locator(".cmp-search__item")).hasCount(2);
    }

    @Test
    public void testScrollDown() throws Exception {
        createSearch();
        openEditor(searchPage);
        openEditDialog(searchPath);
        selectAutocomplete("[name='./searchRoot']", searchRoot);
        saveDialog();
        page.navigate(baseUrl + searchPage + ".html");
        query("Page");
        Locator items = results().locator(".cmp-search__item");
        assertThat(items).hasCount(10);
        results().evaluate("(e) => e.scrollTop = e.scrollHeight");
        assertThat(items).hasCount(20);
    }
}
