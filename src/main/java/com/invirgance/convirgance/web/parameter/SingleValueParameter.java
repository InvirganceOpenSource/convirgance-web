/*
 * The MIT License
 *
 * Copyright 2026 jbanes.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.invirgance.convirgance.web.parameter;

import com.invirgance.convirgance.web.http.HttpRequest;

/**
 * An optional base class to use for single value parameters. Adds a setter for
 * <code>name</code> and automatic handling of <code>defaultValue</code>.  
 * Extending classes only need to implement the core value extraction.
 * 
 * @author jbanes
 */
public abstract class SingleValueParameter implements Parameter
{
    private String name;
    private Object defaultValue;

    @Override
    public String getName()
    {
        return name;
    }

    /**
     * Sets the name of this parameter.
     * 
     * @param name the name of this parameter
     */
    public void setName(String name)
    {
        this.name = name;
    }
    
    /**
     * The value to return if the requested value is null
     * 
     * @return default value to return
     */
    public Object getDefaultValue()
    {
        return defaultValue;
    }

    /**
     * Set the value to return if the requested value is null
     * 
     * @param defaultValue default value to return
     */
    public void setDefaultValue(Object defaultValue)
    {
        this.defaultValue = defaultValue;
    }
    
    /**
     * Extending classes should implement this instead of 
     * {@link #getValue(HttpRequest)}. There is no need to implement the
     * <code>defaultValue</code> logic as it will be handled automatically by 
     * <code>getValue()</code>
     * 
     * @param request The HTTP request to extract values from
     * @return The extracted value
     */
    protected abstract Object getNonDefaultValue(HttpRequest request);

    @Override
    public Object getValue(HttpRequest request)
    {
        var value = getNonDefaultValue(request);
        
        return (value == null) ? this.defaultValue : value;
    }
}
