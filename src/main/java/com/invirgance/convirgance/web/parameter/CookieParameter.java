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
import com.invirgance.convirgance.wiring.annotation.Wiring;

/**
 * Retrieves the value of a named HTTP cookie
 * 
 * @author jbanes
 */
@Wiring
public class CookieParameter extends SingleValueParameter
{
    private String cookie;

    /**
     * The name of the cookie. Defaults to {@link #getName()} if not set. 
     * 
     * @return name of the cookie
     */
    public String getCookie()
    {
        if(this.cookie == null) return this.getName();
        
        return cookie;
    }

    /**
     * Sets the name of the cookie to retrieve. Also sets the name of the 
     * parameter value if no name is set.
     * 
     * @param cookie name of the cookie
     */
    public void setCookie(String cookie)
    {
        this.cookie = cookie;
        
        if(getName() == null) setName(cookie);
    }
    
    @Override
    protected Object getNonDefaultValue(HttpRequest request)
    {
        var name = getCookie();
        
        for(var cookie : request.getCookies())
        {
            if(cookie.getString("name").equals(name))
            {
                return cookie.get("value");
            }
        }
        
        return null;
    }
}
