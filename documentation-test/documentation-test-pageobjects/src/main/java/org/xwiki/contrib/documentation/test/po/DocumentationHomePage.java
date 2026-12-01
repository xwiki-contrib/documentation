/*
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * This is free software; you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation; either version 2.1 of
 * the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this software; if not, write to the Free
 * Software Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA
 * 02110-1301 USA, or see the FSF site: http://www.fsf.org.
 */
package org.xwiki.contrib.documentation.test.po;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import org.xwiki.livedata.test.po.LiveDataElement;
import org.xwiki.livedata.test.po.TableLayoutElement;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.test.ui.po.ViewPage;

/**
 * The home page of the Documentation Application, listing the documentation pages, their reviews and their
 * violations.
 *
 * @version $Id$
 */
public class DocumentationHomePage extends ViewPage
{
    private static final DocumentReference REFERENCE = new DocumentReference("xwiki", List.of("DocApp"), "WebHome");

    private static final String PAGE_TITLE_COLUMN = "Page Title";

    private static final String LOCATION_COLUMN = "Location";

    private static final By BREADCRUMB_ITEM = By.cssSelector(".breadcrumb > li");

    /**
     * @return the home page of the Documentation Application, once loaded
     */
    public static DocumentationHomePage gotoPage()
    {
        getUtil().gotoPage(REFERENCE);
        return new DocumentationHomePage();
    }

    /**
     * @return the table listing the reported documentation violations, once loaded
     */
    public TableLayoutElement getViolations()
    {
        return getTable("allDeveloperExplanationsPages");
    }

    /**
     * @return the table listing the documentation violations marked as false positives, once loaded
     */
    public TableLayoutElement getFalsePositives()
    {
        return getTable("documentationFalsePositives");
    }

    /**
     * Filters the table of the documentation pages on the given page title.
     *
     * @param title the text the listed page titles must contain
     * @return the location of each listed page once filtered (the path of the page names from the wiki root to the
     *     page, the page included, as on the Page Index, with "…" in place of the middle pages of a long path), keyed
     *     by page title, in the order of its rows
     */
    public Map<String, String> getDocumentationPageLocations(String title)
    {
        return getLocations("documentationPages", title);
    }

    /**
     * Filters the table of the documentation reviews on the given page title.
     *
     * @param title the text the listed page titles must contain
     * @return the location of each listed page once filtered (see {@link #getDocumentationPageLocations(String)}),
     *     keyed by page title, in the order of its rows
     */
    public Map<String, String> getReviewLocations(String title)
    {
        return getLocations("documentationReviews", title);
    }

    private Map<String, String> getLocations(String tableId, String title)
    {
        TableLayoutElement table = getTable(tableId);
        table.filterColumn(PAGE_TITLE_COLUMN, title);
        List<WebElement> titles = table.getAllCells(PAGE_TITLE_COLUMN);
        List<WebElement> locations = table.getAllCells(LOCATION_COLUMN);
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < titles.size(); i++) {
            // The separators of the location breadcrumb are CSS content, which isn't part of the text of the cell.
            String location = locations.get(i).findElements(BREADCRUMB_ITEM).stream()
                .map(WebElement::getText)
                .collect(Collectors.joining(" / "));
            result.put(titles.get(i).getText(), location);
        }
        return result;
    }

    private TableLayoutElement getTable(String id)
    {
        TableLayoutElement table = new LiveDataElement(id).getTableLayout();
        table.waitUntilReady(false);
        return table;
    }
}
