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

describe("Panel Selector reorder buttons", function() {

    const PN_PANEL_TITLE = "cq:panelTitle";
    let savedCoral;
    let savedI18nGet;
    let buttons;

    function Button() {
        this.attributes = {};
    }
    Button.prototype.set = function(properties) {
        Object.assign(this, properties);
        return this;
    };
    Button.prototype.setAttribute = function(name, value) {
        this.attributes[name] = value;
    };

    function Cell() {
        this.children = [];
    }
    Cell.prototype.set = function(properties) {
        Object.assign(this, properties);
        return this;
    };
    Cell.prototype.appendChild = function(child) {
        this.children.push(child);
    };

    function createSelector() {
        return {
            _panelContainer: {
                getActiveIndex: function() {
                    return -1;
                }
            },
            _elements: {
                table: {
                    style: {},
                    offsetHeight: 0,
                    items: {
                        add: function() {
                            return {
                                dataset: {},
                                appendChild: function() {}
                            };
                        }
                    }
                }
            }
        };
    }

    beforeEach(function() {
        savedCoral = { Button: Coral.Button, Table: Coral.Table };
        savedI18nGet = Granite.I18n.get;
        buttons = [];

        Coral.Button = function() {
            const button = new Button();
            buttons.push(button);
            return button;
        };
        Coral.Table = { Cell: Cell };
        // mimic the placeholder substitution of the real Granite.I18n
        Granite.I18n.get = function(message, variables) {
            return message.replace(/\{(\d+)\}/g, function(match, index) {
                return variables && variables[index] !== undefined ? variables[index] : match;
            });
        };
    });

    afterEach(function() {
        Coral.Button = savedCoral.Button;
        Coral.Table = savedCoral.Table;
        Granite.I18n.get = savedI18nGet;
    });

    it("gives each reorder button an accessible name built from the panel label", function() {
        const selector = createSelector();

        CQ.CoreComponents.PanelSelector.prototype._createItems.call(selector, [
            { id: "/content/a", name: "item_1", title: "<span>1</span> Teaser: WKND Adventures", label: "Teaser: WKND Adventures" },
            { id: "/content/b", name: "item_2", title: "<span>2</span> Teaser: Downhill Skiing Wyoming", label: "Teaser: Downhill Skiing Wyoming" }
        ]);

        expect(buttons.length).toBe(2);
        expect(buttons[0].attributes["aria-label"]).toBe("Reorder Teaser: WKND Adventures");
        expect(buttons[1].attributes["aria-label"]).toBe("Reorder Teaser: Downhill Skiing Wyoming");
    });

    it("falls back to the item name when no label is available", function() {
        const selector = createSelector();

        CQ.CoreComponents.PanelSelector.prototype._createItems.call(selector, [
            { id: "/content/a", name: "item_1", title: "<span>1</span>" }
        ]);

        expect(buttons[0].attributes["aria-label"]).toBe("Reorder item_1");
    });

    it("builds a plain text label from the component name and the authored panel title", function() {
        const getLabel = CQ.CoreComponents.PanelSelector.prototype.getLabel;
        const item = {};
        item[PN_PANEL_TITLE] = "WKND Adventures";

        expect(getLabel({ displayName: "Teaser" }, item)).toBe("Teaser: WKND Adventures");
    });

    it("uses the item title when there is no authored panel title and omits the separator when there is no title", function() {
        const getLabel = CQ.CoreComponents.PanelSelector.prototype.getLabel;

        expect(getLabel({ displayName: "Teaser" }, { title: "Surf Spots" })).toBe("Teaser: Surf Spots");
        expect(getLabel({ displayName: "Teaser" }, {})).toBe("Teaser");
        expect(getLabel({ displayName: "Teaser" })).toBe("Teaser");
    });

    it("does not add any markup to the label", function() {
        const getLabel = CQ.CoreComponents.PanelSelector.prototype.getLabel;
        const label = getLabel({ displayName: "Teaser" }, { title: "Surf Spots" });

        expect(label).not.toContain("<");
        expect(label).not.toContain("&nbsp;");
    });

});
