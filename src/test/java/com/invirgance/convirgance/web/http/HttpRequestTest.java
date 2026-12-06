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
package com.invirgance.convirgance.web.http;

import com.invirgance.convirgance.json.JSONArray;
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.test.servlet.TestHttpServletRequest;
import com.invirgance.convirgance.test.servlet.TestServletContext;
import com.invirgance.convirgance.web.servlet.ServiceLoader;
import jakarta.servlet.http.Cookie;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 *
 * @author jbanes
 */
public class HttpRequestTest
{
    @TempDir
    Path webappRoot;

    private static final String SELECT_SERVICE = """
        <?xml version="1.0" encoding="UTF-8"?>

        <SelectService>
            <binding>
                <ClasspathInputBinding>
                    <path>/data/customers.json</path>
                    <input>
                        <JSONInput />
                    </input>
                </ClasspathInputBinding>
            </binding>
            <output>
                <JSONOutput />
            </output>
        </SelectService>
        """;

    @Test
    public void testGetCookies()
    {
        var request = new TestHttpServletRequest();
        var cookie = new Cookie("key", "value");
        var expected = new JSONArray<JSONObject>("[{\"name\":\"key\",\"value\":\"value\",\"comment\":null,\"domain\":\"test.com\",\"max_age\":-1,\"secure\":true,\"version\":0,\"http_only\":false}]");
        
        cookie.setDomain("test.com");
        cookie.setHttpOnly(false);
        cookie.setSecure(true);
        
        request.setCookies(cookie);
        
        assertEquals(expected, new HttpRequest(request).getCookies());
    }

    @Test
    public void testGetFileByPath()
    {
        var context = new TestServletContext();
        context.setRealPathRoot(webappRoot.toFile());

        var request = new TestHttpServletRequest();
        request.setServletContext(context);

        var httpRequest = new HttpRequest(request);
        var root = webappRoot.toAbsolutePath().normalize();

        var result = httpRequest.getFileByPath("/data/customers.json");

        assertNotNull(result);
        assertTrue(result.toPath().normalize().startsWith(root));

        // Paths that escape the webapp root resolve to null.
        assertNull(httpRequest.getFileByPath("/../../x"));
    }

    @Test
    public void testCallInvokesService() throws Exception
    {
        // call() resolves through the shared ServiceLoader singleton; clear it
        // (and its cache) so this test starts with a fresh loader.
        Field instance = ServiceLoader.class.getDeclaredField("instance");

        instance.setAccessible(true);
        instance.set(null, null);

        var context = new TestServletContext();
        context.setRealPathRoot(webappRoot.toFile());

        Files.writeString(webappRoot.resolve("customers.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        var request = new TestHttpServletRequest();
        request.setServletContext(context);

        var results = new ArrayList<JSONObject>();

        for(JSONObject record : new HttpRequest(request).call("/customers"))
        {
            results.add(record);
        }

        assertEquals(2, results.size());
        assertEquals("Ada Lovelace", results.get(0).getString("name"));
        assertEquals("78701", results.get(0).getString("zipcode"));
        assertEquals("Grace Hopper", results.get(1).getString("name"));
    }
    
}
