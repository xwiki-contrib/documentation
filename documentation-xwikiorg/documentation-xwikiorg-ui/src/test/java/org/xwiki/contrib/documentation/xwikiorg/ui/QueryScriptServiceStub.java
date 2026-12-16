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
import java.util.List;
import java.util.Map;

import org.xwiki.script.service.ScriptService;

/**
 * Stands for the query script service ({@code $services.query}) in the page tests, finding the extension pages of
 * the extensions wiki by extension id.
 *
 * @version $Id$
 */
public class QueryScriptServiceStub implements ScriptService
{
    private final String wiki;

    private final Map<String, String> pages = new HashMap<>();

    private final List<String> statements = new ArrayList<>();

    private final List<String> bindings = new ArrayList<>();

    /**
     * @param wiki the only wiki holding extension pages, so that a query run on another one finds nothing
     */
    QueryScriptServiceStub(String wiki)
    {
        this.wiki = wiki;
    }

    /**
     * @param statement the XWQL statement
     * @return the query
     */
    public QueryStub xwql(String statement)
    {
        this.statements.add(statement);
        return new QueryStub(this);
    }

    /**
     * @return the pages of the extensions wiki, by extension id, which the tests modify
     */
    Map<String, String> getPages()
    {
        return this.pages;
    }

    /**
     * @return the statement of each query run so far
     */
    List<String> getStatements()
    {
        return this.statements;
    }

    /**
     * @return the bound parameter and the wiki of each query run so far, as {@code <name>=<value>@<wiki>}
     */
    List<String> getBindings()
    {
        return this.bindings;
    }

    /**
     * A query returning the extension page of the bound extension id, when run on the extensions wiki.
     */
    public static class QueryStub
    {
        private final QueryScriptServiceStub service;

        private String parameterName;

        private Object id;

        private String queriedWiki;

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
            this.queriedWiki = wiki;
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
            this.service.bindings.add(this.parameterName + '=' + this.id + '@' + this.queriedWiki);
            String page =
                this.service.wiki.equals(this.queriedWiki) ? this.service.pages.get(this.id) : null;
            return page != null ? List.of(page) : List.of();
        }
    }
}
