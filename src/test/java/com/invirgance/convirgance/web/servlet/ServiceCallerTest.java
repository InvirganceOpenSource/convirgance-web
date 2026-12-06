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
package com.invirgance.convirgance.web.servlet;

import com.invirgance.convirgance.json.JSONArray;
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.test.servlet.TestHttpServletRequest;
import com.invirgance.convirgance.test.servlet.TestServletContext;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link ServiceCaller}, covering {@code select()} against a real
 * fixture service, the missing-service failure path, and the parameter
 * overrides of {@link ServiceCaller.ParameterizedHttpRequest}.
 *
 * @author jbanes
 */
public class ServiceCallerTest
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

    private TestServletContext context;

    @BeforeEach
    public void setUp() throws Exception
    {
        // ServiceCaller.select() resolves through the shared ServiceLoader
        // singleton. Clear the singleton (and its cache) so that each test
        // starts with a fresh loader.
        Field instance = ServiceLoader.class.getDeclaredField("instance");

        instance.setAccessible(true);
        instance.set(null, null);

        // Start from a clean thread state so select() captures a null
        // "request" and the restore-on-exit assertion stays deterministic.
        ServiceState.release();

        context = new TestServletContext();
        context.setRealPathRoot(webappRoot.toFile());
    }

    private TestHttpServletRequest request(String uri)
    {
        var request = new TestHttpServletRequest();

        request.setServletContext(context);
        request.setRequestURI(uri);

        return request;
    }

    @Test
    public void testSelectReturnsServiceResults() throws Exception
    {
        Files.writeString(webappRoot.resolve("customers.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        var results = new ArrayList<JSONObject>();

        for(JSONObject record : ServiceCaller.select(request("/select-results"), "/customers", new JSONObject()))
        {
            results.add(record);
        }

        assertEquals(2, results.size());
        assertEquals("Ada Lovelace", results.get(0).getString("name"));
        assertEquals("78701", results.get(0).getString("zipcode"));
        assertEquals("Grace Hopper", results.get(1).getString("name"));

        // select() restores the previous ServiceState request on the way out.
        assertNull(ServiceState.get("request"));
    }

    @Test
    public void testSelectThrowsForMissingPath()
    {
        // The temp webapp root is empty, so the loader walks up to nothing.
        var failure = assertThrows(IllegalArgumentException.class, () -> ServiceCaller.select(request("/select-missing"), "/missing", new JSONObject()));

        assertEquals("/missing is not found.", failure.getMessage());
    }

    @Test
    public void testParameterizedHttpRequestOverrides()
    {
        var request = new TestHttpServletRequest();

        request.setContextPath("/app");
        request.setRequestURI("/app/original");
        request.setParameter("shadowed", "underlying-value");

        var parameters = new JSONObject();

        parameters.put("scalar", "Ada");
        parameters.put("array", new String[]{ "first", "second" });
        parameters.put("list", new ArrayList<>(List.of("x", "y")));

        // The path has no leading slash; the constructor normalizes it.
        var wrapper = new ServiceCaller.ParameterizedHttpRequest(request, "customers", parameters);

        assertEquals("Ada", wrapper.getParameter("scalar"));

        // The underlying request's parameters are shadowed entirely.
        assertNull(wrapper.getParameter("shadowed"));

        var map = wrapper.getParameterMap();

        assertEquals(3, map.size());
        assertArrayEquals(new String[]{ "first", "second" }, map.get("array"));
        assertArrayEquals(new String[]{ "x", "y" }, map.get("list"));
        assertArrayEquals(new String[]{ "Ada" }, map.get("scalar"));

        var names = new ArrayList<String>();

        for(String name : wrapper.getParameterNames()) names.add(name);

        Collections.sort(names);

        assertEquals(List.of("array", "list", "scalar"), names);

        // contextPath of the underlying request + the normalized path.
        assertEquals("/app/customers", wrapper.getRequestURI());
    }

    @Test
    public void testParameterizedHttpRequestGetParameterValues()
    {
        var request = new TestHttpServletRequest();

        var parameters = new JSONObject();

        parameters.put("scalar", "Ada");
        parameters.put("json", new JSONArray<>(List.of("a", "b", "c"))); // This is teh correct way to store multiple parameters
        parameters.put("list", new ArrayList<>(List.of("x", "y")));
        parameters.put("array", new String[]{ "first", "second" });

        var wrapper = new ServiceCaller.ParameterizedHttpRequest(request, "customers", parameters);

        // Per the servlet contract, getParameterValues returns only the
        // values of the named parameter — not every value in the map. This
        // test fails against the current implementation, which ignores its
        // name argument and returns all parameter values (see test-case-plan
        // findings).
        assertArrayEquals(new String[]{ "Ada" }, wrapper.getParameterValues("scalar"));
        assertArrayEquals(new String[]{ "a", "b", "c" }, wrapper.getParameterValues("json"));
        assertArrayEquals(new String[]{ "x", "y" }, wrapper.getParameterValues("list"));
        assertArrayEquals(new String[]{ "first", "second" }, wrapper.getParameterValues("array"));
        assertNull(wrapper.getParameterValues("missing"));
    }
}