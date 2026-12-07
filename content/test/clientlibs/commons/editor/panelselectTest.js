/*******************************************************************************
 * Copyright 2026 Adobe
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 ******************************************************************************/
describe("Panel Selector getTitle", function() {

    const PN_PANEL_TITLE = "cq:panelTitle";
    let getTitle;
    let savedIsEnabled;

    beforeAll(function() {
        getTitle = CQ.CoreComponents.PanelSelector.prototype.getTitle;
    });

    beforeEach(function() {
        savedIsEnabled = Granite.Toggles.isEnabled;
    });

    afterEach(function() {
        Granite.Toggles.isEnabled = savedIsEnabled;
    });

    it("encodes the authored panel title before building the selector markup", function() {
        // CT_SITES-49051 gates the sanitization; force it enabled (mock default is off).
        Granite.Toggles.isEnabled = function() {
            return true;
        };

        const item = {};
        item[PN_PANEL_TITLE] = "</span><img src=\"x\" onerror=\"window.__panelHandlerFired = true\">";

        const title = getTitle({ displayName: "Accordion" }, item, 1);

        expect(title).not.toContain("<img");
        expect(title).not.toContain("<span class='foundation-layout-util-subtletext'></span>");
        expect(title).toContain("&lt;");

        // Rendering the title as markup must not create an executable image element.
        window.__panelHandlerFired = false;
        const host = document.createElement("div");
        host.innerHTML = title;
        expect(host.querySelector("img")).toBeNull();
        expect(window.__panelHandlerFired).toBe(false);
        delete window.__panelHandlerFired;
    });

    it("returns the raw authored title when sanitization is disabled", function() {
        Granite.Toggles.isEnabled = function(key) {
            return key !== "CT_SITES-49051";
        };

        const item = {};
        item[PN_PANEL_TITLE] = "<b>My Panel</b>";

        const title = getTitle({ displayName: "Accordion" }, item, 1);

        expect(title).toContain("<b>My Panel</b>");
    });

});

describe("Panel Selector getPlainTitle", function() {

    const PN_PANEL_TITLE = "cq:panelTitle";
    let getPlainTitle;

    beforeAll(function() {
        getPlainTitle = CQ.CoreComponents.PanelSelector.prototype.getPlainTitle;
    });

    it("combines the display name and cq:panelTitle", function() {
        const item = {};
        item[PN_PANEL_TITLE] = "WKND Adventures";

        expect(getPlainTitle({ displayName: "Teaser" }, item)).toBe("Teaser: WKND Adventures");
    });

    it("falls back to the item title", function() {
        expect(getPlainTitle({ displayName: "Teaser" }, { title: "Featured" }))
            .toBe("Teaser: Featured");
    });

    it("returns only the display name when no subtitle exists", function() {
        expect(getPlainTitle({ displayName: "Accordion" }, null)).toBe("Accordion");
    });

});

describe("Panel Selector reorder button accessibility", function() {

    let createItems;
    let savedCoralTable;
    let savedCoralButton;
    let savedI18nGet;

    beforeAll(function() {
        createItems = CQ.CoreComponents.PanelSelector.prototype._createItems;
    });

    beforeEach(function() {
        savedCoralTable = Coral.Table;
        savedCoralButton = Coral.Button;
        savedI18nGet = Granite.I18n.get;

        function Cell() {}
        Cell.prototype.set = function(options) {
            this.content = options.content;
            return this;
        };
        Cell.prototype.appendChild = function(child) {
            this.child = child;
        };

        Coral.Table = function() {};
        Coral.Table.Cell = Cell;

        Coral.Button = function() {};
        Coral.Button.prototype.set = function(options) {
            this.options = options;
            return this;
        };
        Coral.Button.prototype.setAttribute = function(name, value) {
            this[name] = value;
        };

        Granite.I18n.get = function(message, title) {
            return message.replace("{0}", title);
        };
    });

    afterEach(function() {
        Coral.Table = savedCoralTable;
        Coral.Button = savedCoralButton;
        Granite.I18n.get = savedI18nGet;
    });

    it("uses the plain title for the reorder button accessible name", function() {
        const row = {
            appendChild: function() {},
            dataset: {}
        };
        const table = {
            items: {
                add: function() {
                    return row;
                }
            },
            style: {},
            offsetHeight: 0
        };
        const selector = Object.create(CQ.CoreComponents.PanelSelector.prototype);
        selector._panelContainer = {
            getActiveIndex: function() {
                return 0;
            }
        };
        selector._elements = { table: table };

        createItems.call(selector, [{
            id: "/content/teaser",
            name: "item1",
            title: "<b>Teaser: WKND Adventures</b>",
            plainTitle: "Teaser: WKND Adventures"
        }]);

        expect(selector._elements.reorderButtons.length).toBe(1);
        expect(selector._elements.reorderButtons[0]["aria-label"])
            .toBe("Reorder Teaser: WKND Adventures");
    });

    it("falls back to the item name for the accessible name", function() {
        const table = {
            items: {
                add: function() {
                    return { appendChild: function() {}, dataset: {} };
                }
            },
            style: {},
            offsetHeight: 0
        };
        const selector = Object.create(CQ.CoreComponents.PanelSelector.prototype);
        selector._panelContainer = {
            getActiveIndex: function() {
                return 0;
            }
        };
        selector._elements = { table: table };

        createItems.call(selector, [{
            id: "/content/panel",
            name: "item1",
            title: "Panel"
        }]);

        expect(selector._elements.reorderButtons[0]["aria-label"]).toBe("Reorder item1");
    });

});
