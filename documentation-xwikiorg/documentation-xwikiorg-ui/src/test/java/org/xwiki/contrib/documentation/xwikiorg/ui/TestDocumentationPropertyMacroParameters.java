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

import org.xwiki.properties.annotation.PropertyId;

/**
 * Parameters of {@link TestDocumentationPropertyMacro}: the parameters of the {@code documentationProperty} macro.
 *
 * @version $Id$
 */
public class TestDocumentationPropertyMacroParameters
{
    private String className = "";

    private String property = "";

    /**
     * @return the class of the object holding the property to display
     */
    public String getClassName()
    {
        return this.className;
    }

    /**
     * @param className the class of the object holding the property to display
     */
    @PropertyId("class")
    public void setClassName(String className)
    {
        this.className = className;
    }

    /**
     * @return the name of the property to display
     */
    public String getProperty()
    {
        return this.property;
    }

    /**
     * @param property the name of the property to display
     */
    public void setProperty(String property)
    {
        this.property = property;
    }
}
