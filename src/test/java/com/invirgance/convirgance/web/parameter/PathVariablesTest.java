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

import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.test.servlet.TestHttpServletRequest;
import com.invirgance.convirgance.web.http.HttpRequest;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 *
 * @author jbanes
 */
public class PathVariablesTest
{

    @Test
    public void testSingleVariable()
    {
        var parameter = new PathVariables();
        var request = new TestHttpServletRequest();
        var result = new JSONObject();
        
        request.setContextPath("");
        request.setRequestURI("/customers/12345");
        parameter.setPath("/customers/{customer_id}");
        parameter.getValues(new HttpRequest(request), result);
        
        
        request.setRequestURI("/customers/x123456");
        parameter.setPath("/customers/x{customer_id_2}");
        parameter.getValues(new HttpRequest(request), result);
        
        request.setRequestURI("/customers/x1234567y");
        parameter.setPath("/customers/x{customer_id_3}y/");
        parameter.getValues(new HttpRequest(request), result);
        
        assertEquals(3, result.size());
        assertEquals("12345", result.get("customer_id"));
        assertEquals("123456", result.get("customer_id_2"));
        assertEquals("1234567", result.get("customer_id_3"));
    }
    
    @Test
    public void testMultipleVariables()
    {
        var parameter = new PathVariables();
        var request = new TestHttpServletRequest();
        var result = new JSONObject();
        
        request.setContextPath("");
        request.setRequestURI("/customers/12345/orders/id321o/order_lines/4");
        parameter.setPath("/customers/{customer_id}/orders/id{order_id}o/order_lines/{order_line_id}");
        parameter.getValues(new HttpRequest(request), result);
        
        assertEquals(3, result.size());
        assertEquals("12345", result.get("customer_id"));
        assertEquals("321", result.get("order_id"));
        assertEquals("4", result.get("order_line_id"));
    }

    @Test
    public void testMissingVariables()
    {
        var parameter = new PathVariables();
        var request = new TestHttpServletRequest();
        var result = new JSONObject();
        
        request.setContextPath("");
        request.setRequestURI("/customers/12345/orders");
        parameter.setPath("/customers/{customer_id}/orders/id{order_id}o/order_lines/{order_line_id}");
        parameter.getValues(new HttpRequest(request), result);
        
        assertEquals(1, result.size());
        assertEquals("12345", result.get("customer_id"));
    }
    
    @Test
    public void testNoVariables()
    {
        var parameter = new PathVariables();
        var request = new TestHttpServletRequest();
        var result = new JSONObject();
        
        request.setRequestURI("/customers");
        parameter.setPath("/customers/{customer_id}/orders/id{order_id}o/order_lines/{order_line_id}");
        parameter.getValues(new HttpRequest(request), result);
        
        assertEquals(0, result.size());
    }
    
    @Test
    public void testContextPath()
    {
        var parameter = new PathVariables();
        var request = new TestHttpServletRequest();
        var result = new JSONObject();
        
        request.setContextPath("/test-server");
        request.setRequestURI("/customers/12345/orders");
        parameter.setPath("/test-server/customers/{customer_id}/orders/id{order_id}o/order_lines/{order_line_id}");
        parameter.getValues(new HttpRequest(request), result);
        
        assertEquals(1, result.size());
        assertEquals("12345", result.get("customer_id"));
    }
}
