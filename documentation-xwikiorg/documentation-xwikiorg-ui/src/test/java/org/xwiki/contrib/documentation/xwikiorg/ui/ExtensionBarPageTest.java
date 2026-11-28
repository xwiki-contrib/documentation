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
package org.xwiki.contrib.documentation.xwikiorg.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.RenderingScriptServiceComponentList;
import org.xwiki.rendering.internal.configuration.DefaultRenderingConfigurationComponentList;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.script.service.ScriptService;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.page.HTML50ComponentList;
import org.xwiki.test.page.PageTest;
import org.xwiki.test.page.XWikiSyntax21ComponentList;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;
import com.xpn.xwiki.objects.meta.DBListMetaClass;
import com.xpn.xwiki.objects.meta.PageMetaClass;
import com.xpn.xwiki.objects.meta.StaticListMetaClass;
import com.xpn.xwiki.objects.meta.StringMetaClass;
import com.xpn.xwiki.objects.meta.TextAreaMetaClass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Page test of the bar displayed by the {@code DocApp.Code.DocumentationExtensionUIX} UI extension at the top of the
 * Administrator documentation pages of non-bundled extensions, naming the documented extension and linking to its
 * page on extensions.xwiki.org.
 *
 * @version $Id$
 */
@ComponentList({
    DBListMetaClass.class,
    PageMetaClass.class,
    StaticListMetaClass.class,
    StringMetaClass.class,
    TextAreaMetaClass.class
})
@RenderingScriptServiceComponentList
@DefaultRenderingConfigurationComponentList
@XWikiSyntax21ComponentList
@HTML50ComponentList
class ExtensionBarPageTest extends PageTest
{
    private static final List<String> CODE_SPACE = List.of("DocApp", "Code");

    private static final DocumentReference EXTENSION_CLASS =
        new DocumentReference("xwiki", CODE_SPACE, "DocumentationExtensionClass");

    private static final DocumentReference DOCUMENTATION_CLASS =
        new DocumentReference("xwiki", CODE_SPACE, "DocumentationClass");

    private static final List<String> EXTENSIONS_ADMIN = List.of("documentation", "extensions", "admin");

    private static final String ADMINISTRATOR = "administrator";

    private static final String S3_ID = "org.xwiki.contrib:s3-blob-store";

    private static final String MESSAGE_KEY = "docapp.xwikiorg.extensionBar.message";

    private static final String EXTENSIONS_WIKI = "extensions";

    private final QueryScriptServiceStub queryService = new QueryScriptServiceStub();

    private final WikiScriptServiceStub wikiService = new WikiScriptServiceStub();

    private String uixContent;

    @BeforeEach
    void setUp() throws Exception
    {
        loadPage(EXTENSION_CLASS);
        // DocApp.Code.DocumentationClass is provided by documentation-ui: only its target field is needed here.
        XWikiDocument documentationClass = this.xwiki.getDocument(DOCUMENTATION_CLASS, this.context);
        documentationClass.getXClass().addStaticListField("target", "Target", "user|administrator|developer");
        this.xwiki.saveDocument(documentationClass, this.context);
        XWikiDocument uixDocument = loadPage(new DocumentReference("xwiki", CODE_SPACE, "DocumentationExtensionUIX"));
        this.uixContent = uixDocument.getXObject(new DocumentReference("xwiki", "XWiki", "UIExtensionClass"))
            .getLargeStringValue("content");

        this.componentManager.registerComponent(ScriptService.class, "query", this.queryService);
        this.componentManager.registerComponent(ScriptService.class, "wiki", this.wikiService);

        // The "extensions" wiki is an extension repository, holding the page of the S3 Blob Store extension.
        this.wikiService.wikis.add(EXTENSIONS_WIKI);
        this.xwiki.saveDocument(this.xwiki.getDocument(
            new DocumentReference(EXTENSIONS_WIKI, "ExtensionCode", "ExtensionClass"), this.context), this.context);
        addExtensionPage(S3_ID, "S3 Blob Store", "S3 Blob Store");
    }

    @Test
    void barNamesAndLinksTheExtension() throws Exception
    {
        Element bar = renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, "xwiki:" + S3_ID);

        Elements links = bar.select(".docapp-extension-bar-message a");
        assertEquals(1, links.size());
        assertEquals("S3 Blob Store", links.get(0).text());
        assertEquals("id=org.xwiki.contrib%3As3-blob-store", getQueryString(links.get(0)));
        assertTrue(bar.select(".docapp-extension-bar-message").text().startsWith(MESSAGE_KEY));

        Elements actions = bar.select(".docapp-extension-bar-action a");
        assertEquals(1, actions.size());
        assertEquals("docapp.xwikiorg.extensionBar.action", actions.get(0).text());
        assertEquals("id=org.xwiki.contrib%3As3-blob-store", getQueryString(actions.get(0)));
    }

    @Test
    void extensionIdIsDisplayedWhenTheExtensionPageIsNotFound() throws Exception
    {
        Element bar = renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, "org.example:unknown]]{{x>>y~z");

        Elements links = bar.select(".docapp-extension-bar-message a");
        assertEquals(1, links.size());
        assertEquals("org.example:unknown]]{{x>>y~z", links.get(0).text());
        assertEquals("id=org.example%3Aunknown%5D%5D%7B%7Bx%3E%3Ey%7Ez", getQueryString(links.get(0)));
    }

    @Test
    void extensionIdIsDisplayedWithoutExtensionsWiki() throws Exception
    {
        this.wikiService.wikis.clear();

        Element bar = renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, S3_ID);

        assertEquals(List.of(S3_ID), bar.select(".docapp-extension-bar-message a").eachText());
        assertTrue(this.queryService.statements.isEmpty());
    }

    @Test
    void extensionIdIsDisplayedWhenTheExtensionsWikiIsNotAnExtensionRepository() throws Exception
    {
        this.xwiki.deleteDocument(this.xwiki.getDocument(
            new DocumentReference(EXTENSIONS_WIKI, "ExtensionCode", "ExtensionClass"), this.context), this.context);

        Element bar = renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, S3_ID);

        assertEquals(List.of(S3_ID), bar.select(".docapp-extension-bar-message a").eachText());
        assertTrue(this.queryService.statements.isEmpty());
    }

    @Test
    void extensionPageIsFoundFromTheExtensionId() throws Exception
    {
        renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, "xwiki:" + S3_ID);

        assertEquals(List.of("where doc.object(ExtensionCode.ExtensionClass).id = :id"),
            this.queryService.statements);
        assertEquals(List.of("id=" + S3_ID + "@" + EXTENSIONS_WIKI), this.queryService.bindings);
    }

    @Test
    void extensionTitleIsEscaped() throws Exception
    {
        String title = "{{/html}}{{velocity}}x{{/velocity}}<img src=x onerror=alert(1)>";
        addExtensionPage("org.example:evil", "Evil", title);

        Element bar = renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, "org.example:evil");

        assertEquals(List.of(title), bar.select(".docapp-extension-bar-message a").eachText());
        assertTrue(bar.select("img").isEmpty());
    }

    @Test
    void severalExtensionsAreListedWithoutAction() throws Exception
    {
        Element bar = renderBar(EXTENSIONS_ADMIN, ADMINISTRATOR, "xwiki:" + S3_ID, "npm:@xwiki/package",
            "xwiki:org.example:other");

        Elements links = bar.select(".docapp-extension-bar-message a");
        assertEquals(List.of("S3 Blob Store", "org.example:other"), links.eachText());
        assertTrue(bar.select(".docapp-extension-bar-message").text()
            .startsWith("docapp.xwikiorg.extensionBar.messages"));
        assertTrue(bar.select(".docapp-extension-bar-action").isEmpty());
    }

    @Test
    void noBarOnNonAdministratorPages() throws Exception
    {
        assertTrue(render(EXTENSIONS_ADMIN, "user", S3_ID).select(".docapp-extension-bar").isEmpty());
    }

    @Test
    void noBarOnBundledExtensionPages() throws Exception
    {
        List<String> xsAdmin = List.of("documentation", "xs", "admin");
        assertTrue(render(xsAdmin, ADMINISTRATOR, S3_ID).select(".docapp-extension-bar").isEmpty());
    }

    @Test
    void noBarForNPMPackagesOnly() throws Exception
    {
        assertTrue(render(EXTENSIONS_ADMIN, ADMINISTRATOR, "npm:@xwiki/package").select(".docapp-extension-bar")
            .isEmpty());
    }

    private void addExtensionPage(String extensionId, String pageName, String title) throws Exception
    {
        XWikiDocument extensionPage = this.xwiki.getDocument(
            new DocumentReference(EXTENSIONS_WIKI, "Extension", pageName), this.context);
        extensionPage.setTitle(title);
        this.xwiki.saveDocument(extensionPage, this.context);
        this.queryService.pages.put(extensionId, "Extension." + pageName);
    }

    private String getQueryString(Element link)
    {
        return StringUtils.substringAfter(link.attr("href"), "?");
    }

    private Element renderBar(List<String> spaces, String target, String... extensionIds) throws Exception
    {
        Elements bars = render(spaces, target, extensionIds).select(".docapp-extension-bar");
        assertEquals(1, bars.size());
        return bars.get(0);
    }

    private Document render(List<String> spaces, String target, String... extensionIds) throws Exception
    {
        XWikiDocument page = this.xwiki.getDocument(new DocumentReference("xwiki", spaces, "WebHome"), this.context);
        page.setSyntax(Syntax.XWIKI_2_1);
        page.setContent(this.uixContent);
        BaseObject documentationObject = page.newXObject(DOCUMENTATION_CLASS, this.context);
        documentationObject.setStringValue("target", target);
        BaseObject extensionObject = page.newXObject(EXTENSION_CLASS, this.context);
        extensionObject.setStringListValue("id", List.of(extensionIds));
        this.xwiki.saveDocument(page, this.context);

        // Make the page the current document, so that $doc is bound to it in the UI extension content.
        this.context.setDoc(page);
        return renderHTMLPage(page);
    }

    /**
     * Stands for the wiki script service ({@code $services.wiki}), where the "extensions" wiki exists.
     */
    public static class WikiScriptServiceStub implements ScriptService
    {
        private final Set<String> wikis = new HashSet<>();

        /**
         * @param wikiId the identifier of a wiki
         * @return {@code true} if the wiki exists
         */
        public boolean exists(String wikiId)
        {
            return this.wikis.contains(wikiId);
        }
    }

    /**
     * Stands for the query script service ({@code $services.query}), finding the extension pages of the
     * "extensions" wiki by extension id.
     */
    public static class QueryScriptServiceStub implements ScriptService
    {
        private final Map<String, String> pages = new HashMap<>();

        private final List<String> statements = new ArrayList<>();

        private final List<String> bindings = new ArrayList<>();

        /**
         * @param statement the XWQL statement
         * @return the query
         */
        public QueryStub xwql(String statement)
        {
            this.statements.add(statement);
            return new QueryStub(this);
        }
    }

    /**
     * A query returning the extension page of the bound extension id, when on the "extensions" wiki.
     */
    public static class QueryStub
    {
        private final QueryScriptServiceStub service;

        private String parameterName;

        private Object id;

        private String wiki;

        QueryStub(QueryScriptServiceStub service)
        {
            this.service = service;
        }

        /**
         * @param name the parameter name
         * @param value the parameter value
         * @return this query
         */
        public QueryStub bindValue(String name, Object value)
        {
            this.parameterName = name;
            this.id = value;
            return this;
        }

        /**
         * @param wiki the wiki to run the query on
         * @return this query
         */
        public QueryStub setWiki(String wiki)
        {
            this.wiki = wiki;
            return this;
        }

        /**
         * @param limit the maximum number of results
         * @return this query
         */
        public QueryStub setLimit(int limit)
        {
            return this;
        }

        /**
         * @return the extension page found, if any
         */
        public List<String> execute()
        {
            this.service.bindings.add(this.parameterName + '=' + this.id + '@' + this.wiki);
            String page = EXTENSIONS_WIKI.equals(this.wiki) ? this.service.pages.get(this.id) : null;
            return page != null ? List.of(page) : List.of();
        }
    }
}
