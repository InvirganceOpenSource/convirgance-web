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

import com.invirgance.convirgance.ConvirganceException;
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.web.http.HttpRequest;
import com.invirgance.convirgance.web.service.Service;

/**
 * Implemented by parameters that need to return multiple key/value pairs
 * instead of a single value. Overrides {@link Parameter#getValue(HttpRequest)}
 * to return a JSONObject of the key/value pairs for backwards compatibility.
 * However, most {@link Service} implementations will understand how to use this
 * and will integrate the values rather than obtaining a {@link JSONObject}.
 * 
 * @author jbanes
 */
public interface MultiValueParameter extends Parameter
{
    /**
     * Throws a ConvirganceException to prevent backwards compatibility unless
     * overridden by an implementing class.
     * 
     * @return always throws a ConvirganceException
     * @throws ConvirganceException Multi-Value parameters do not set a name
     */
    @Override
    public default String getName()
    {
        throw new ConvirganceException("Multi-Value parameters do not set a name");
    }
    
    /**
     * Returns a JSONObject of the key/value pairs retrieved by this 
     * implementation. This exists for backwards compatibility and will only
     * work if {@link #getName()} is overridden.
     * 
     * @param request The HTTP request to extract values from
     * @return a JSONObject of key/value pairs
     */
    @Override
    public default JSONObject getValue(HttpRequest request)
    {
        var value = new JSONObject();
        
        getValues(request, value);
        
        return value;
    }
    
    /**
     * Acts as a visitor-pattern version of {@link #getValue(HttpRequest)} where
     * the passed in <code>parameters</code> is populated with the key/value
     * pairs rather than returning a value.
     * 
     * @param request The HTTP request to extract values from
     * @param parameters The parameters object to update with multiple key/value pairs
     */
    public void getValues(HttpRequest request, JSONObject parameters);
    
}
