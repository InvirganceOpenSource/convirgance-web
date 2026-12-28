/*
 * Copyright 2024 INVIRGANCE LLC

Permission is hereby granted, free of charge, to any person obtaining a copy 
of this software and associated documentation files (the “Software”), to deal 
in the Software without restriction, including without limitation the rights to 
use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies 
of the Software, and to permit persons to whom the Software is furnished to do 
so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all 
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED “AS IS”, WITHOUT WARRANTY OF ANY KIND, EXPRESS OR 
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, 
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE 
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER 
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, 
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE 
SOFTWARE.
 */
package com.invirgance.convirgance.web.http;

import com.invirgance.convirgance.ConvirganceException;
import com.invirgance.convirgance.json.JSONArray;
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.web.service.Processable;
import com.invirgance.convirgance.web.service.Routable;
import com.invirgance.convirgance.web.service.Service;
import com.invirgance.convirgance.web.servlet.JakartaParameterizedRequest;
import com.invirgance.convirgance.web.servlet.JakartaRedirectedResponse;
import com.invirgance.convirgance.web.servlet.JavaEEParameterizedRequest;
import com.invirgance.convirgance.web.servlet.JavaEERedirectedResponse;
import com.invirgance.convirgance.web.servlet.ServiceLoader;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Map;

/**
 * Wrapper for HTTP servlet request objects.<br>
 * <br>
 * Provides access to common HTTP request elements:
 * <ul>
 * <li>Request parameters and headers</li>
 * <li>Request path information</li>
 * <li>Client and server information</li>
 * <li>Request body content</li>
 * </ul>
 * 
 * @author jbanes
 */
public class HttpRequest
{
    private Object request;

    /**
     * Creates a HttpRequest using the provided object.
     * 
     * @param request An objects with request options.
     */
    public HttpRequest(Object request)
    {
        this.request = request;
    }
    
    private Object execMethod(Object obj, String methodName, Object... parameters)
    {
        try
        {
            for(var method : obj.getClass().getMethods())
            {
                if(!method.getName().equals(methodName)) continue;
                if(method.getParameterCount() != parameters.length) continue;

                method.setAccessible(true);
                
                return method.invoke(obj, parameters);
            }
            
            throw new ConvirganceException("Method " + methodName + " with " + parameters.length + " parameters not found");
        }
        catch(Exception e) { throw new ConvirganceException(e); }
    }
    
    private Object execMethod(Object obj, String methodName, Class[] types, Object... parameters)
    {
        Class clazz = obj.getClass();
        Method method;

        try
        {
            method = clazz.getMethod(methodName, types);
            
            method.setAccessible(true);
            
            return method.invoke(obj, parameters);
        }
        catch(Exception e) { throw new ConvirganceException(e); }
    }
    
    private Object execRequestMethod(String methodName, Object... parameters)
    {
        Class clazz = request.getClass();
        Class[] types = new Class[parameters.length];
        Method method;
        
        for(int i=0; i<parameters.length; i++) types[i] = parameters[i].getClass();
        
        try
        {
            method = clazz.getMethod(methodName, types);
                    
            method.setAccessible(true);
            
            return method.invoke(request, parameters);
        }
        catch(Exception e) { throw new ConvirganceException(e); }
    }
    
    /**
     * Gets the context/request path.
     * 
     * @return The path.
     */
    public String getContextPath()
    {
        return (String)execRequestMethod("getContextPath");
    }
    
    /**
     * Returns an array of cookies sent by the browser. Each cookie has the 
     * following attributes:
     * <ul>
     * <li><b>name</b></li>
     * <li><b>value</b></li>
     * <li><b>comment</b></li>
     * <li><b>domain</b></li>
     * <li><b>max_age</b></li>
     * <li><b>secure</b></li>
     * <li><b>version</b></li>
     * <li><b>http_only</b></li>
     * </ul>
     * 
     * @return array of cookies sent by the browser
     */
    public JSONArray<JSONObject> getCookies()
    {
        var cookies = (Object[])execRequestMethod("getCookies");
        var results = new JSONArray<JSONObject>();
        
        JSONObject result;
        Class clazz;
        String name;
        
        try
        {
            for(var cookie : cookies)
            {
                result = new JSONObject(true);
                clazz = cookie.getClass();
                name = (String)clazz.getMethod("getName").invoke(cookie);

                result.put("name", name);
                result.put("value", clazz.getMethod("getValue").invoke(cookie));
                result.put("comment", clazz.getMethod("getComment").invoke(cookie));
                result.put("domain", clazz.getMethod("getDomain").invoke(cookie));
                result.put("max_age", clazz.getMethod("getMaxAge").invoke(cookie));
                result.put("secure", clazz.getMethod("getSecure").invoke(cookie));
                result.put("version", clazz.getMethod("getVersion").invoke(cookie));
                result.put("http_only", clazz.getMethod("isHttpOnly").invoke(cookie));
                
                results.add(result);
            }
        }
        catch(IllegalAccessException | InvocationTargetException | NoSuchMethodException | SecurityException e)
        {
            throw new ConvirganceException(e);
        }
        
        return results;
    }
    
    /**
     * Gets epoch for the provided date header.
     * 
     * @param name A date header.
     * @return The date.
     */
    public long getDateHeader(String name)
    {
        return (long)execRequestMethod("getDateHeader", name);
    }
    
    /**
     * Returns the value of the provided header.
     * For example "Accept-Encoding" would return the supported types of 
     * compression encoding.
     * 
     * @param name A header name.
     * @return The value.
     */
    public String getHeader(String name)
    {
        return (String)execRequestMethod("getHeader", name);
    }
    
    /**
     * Returns the value of the provided header.
     * For example "Accept-Encoding" would return the supported types of 
     * compression encoding.
     * 
     * @param name A header name.
     * @return The value as an {@link Iterable}.
     */    
    public Iterable<String> getHeaders(String name)
    {
        Enumeration<String> enumeration = (Enumeration<String>)execRequestMethod("getHeaders", name);
        
        return Collections.list(enumeration);
    }
    
    /**
     * Returns the request headers with the name.
     * 
     * @return The list of header names as an {@link Iterable}.
     */      
    public Iterable<String> getHeaderNames()
    {
        Enumeration<String> enumeration = (Enumeration<String>)execRequestMethod("getHeaderNames");
        
        return Collections.list(enumeration);
    }
    
    /**
     * Returns the request header with the name.
     * 
     * @param name A header name.
     * @return The value parsed as an int.
     */      
    public int getIntHeader(String name)
    {
        return Integer.parseInt(getHeader(name));
    }
    
    /**
     * Returns the request header with the name.
     * 
     * @param name A header name.
     * @return The value parsed as an long.
     */          
    public long getLongHeader(String name)
    {
        return Long.parseLong(getHeader(name));
    }

    /**
     * Returns the request method.
     * 
     * @return The method.
     */          
    public String getMethod()
    {
        return (String)execRequestMethod("getMethod");
    }
    
    /**
     * Returns the path info including extra information after the path.
     * 
     * @return The request path.
     */     
    public String getPathInfo()
    {
        return (String)execRequestMethod("getPathInfo");
    }
    
    /**
     * Returns any extra path information after the servlet name but before 
     * the query string, and translated it into a real path
     * 
     * @return The path.
     */         
    public String getPathTranslated()
    {
        return (String)execRequestMethod("getPathTranslated");
    }
    
    /**
     * Returns query information included after the request path.
     * 
     * @return A string.
     */
    public String getQueryString()
    {
        return (String)execRequestMethod("getQueryString");
    }
    
    // TODO: getRemoteUser
    // TODO: isUserInRole
    // TODO: getUserPrincipal
    // TODO: getRequestedSessionId
    
    /**
     * Returns the full request path, including the protocol but not the 
     * query string.
     * 
     * @return The URI.
     */
    public String getRequestURI()
    {
        return (String)execRequestMethod("getRequestURI");
    }

    /**
     * Returns the request URL.
     * 
     * @return The URL.
     */    
    public StringBuffer getRequestURL()
    {
        return (StringBuffer)execRequestMethod("getRequestURL");
    }
    
    /**
     * Returns the servlet path.
     * 
     * @return The path.
     */      
    public String getServletPath()
    {
        return (String)execRequestMethod("getServletPath");
    }
    
    public Session getSession()
    {
        return new Session(execRequestMethod("getSession"));
    }
    
    // TODO: getSession(boolean create)
    // TODO: isRequestedSessionIdValid()
    // TODO: isRequestedSessionIdFromCookie()
    // TODO: isRequestedSessionIdFromURL()
    
    // TODO: authenticate()
    // TODO: login()
    // TODO: logout()
    
    // TODO: getParts()
    // TODO: getPart(String name)
    
    // TODO: getAttribute(String name)
    // TODO: getAttributeNames()
    
    public Object getAttribute(String name)
    {
        return execRequestMethod("getAttribute", name);
    }
    
    public Object setAttribute(String name, Object value)
    {
        return execRequestMethod("setAttribute", name, value);
    }
    
    /**
     * Returns the character encoding provided in the request.
     * 
     * @return The character encoding.
     */    
    public String getCharacterEncoding()
    {
        return (String)execRequestMethod("getCharacterEncoding");
    }
    
    // TODO: setCharacterEncoding(String encoding)
    
// TODO: Extend to long? There is a getContentLengthLong() in servlet 3.1
//    public int getContentLength() 
//    {
//        return (int)execRequestMethod("getContentLength");
//    }
  
    /**
     * Returns the content-type request header.
     * 
     * @return The content type.
     */
    public String getContentType()
    {
        return (String)execRequestMethod("getContentType");
    }
    
    /**
     * Returns an {@link InputStream} of the requests body.
     * 
     * @return The body.
     */
    public InputStream getInputStream()
    {
        return (InputStream)execRequestMethod("getInputStream");
    }
    
    /**
     * Returns the value of the parameter.
     * 
     * @param name Parameter name.
     * @return The value.
     */
    public String getParameter(String name)
    {
        return (String)execRequestMethod("getParameter", name);
    }
    
    /**
     * Returns the parameters names.
     * 
     * @return An {@link Iterable} of the parameter names. 
     */
    public Iterable<String> getParameterNames()
    {
        Enumeration<String> enumeration = (Enumeration<String>)execRequestMethod("getParameterNames");
        
        return Collections.list(enumeration);
    }
    
    /**
     * Returns the values for the parameter with the provided name.
     * 
     * @param name The parameter name.
     * @return An array containing the values.
     */
    public String[] getParameterValues(String name)
    {
        return (String[])execRequestMethod("getParameterValues", name);
    }
    
    /**
     * Returns a map representing the request information.
     * 
     * @return The request.
     */
    public Map<String,String[]> getParameterMap()
    {
        return (Map<String,String[]>)execRequestMethod("getParameterMap");
    }
    
    /**
     * Returns the protocol used for the request.
     * 
     * @return The protocol.
     */    
    public String getProtocol()
    {
        return (String)execRequestMethod("getProtocol");
    }
    
    /**
     * Returns the scheme used for the request.
     * Example: HTTP, HTTPS
     * 
     * @return The scheme.
     */
    public String getScheme()
    {
        return (String)execRequestMethod("getScheme");
    }
    
    /**
     * Returns the host name of the request.
     * Could also be the "server name" or the IP address.
     * 
     * @return The value.
     */    
    public String getServerName()
    {
        return (String)execRequestMethod("getServerName");
    }
    
    /**
     * Returns the port the request was sent from.
     * 
     * @return The port number.
     */    
    public int getServerPort()
    {
        return (int)execRequestMethod("getServerPort");
    }
    
    // TODO: getReader()
    
    /**
     * Returns the IP address of the client. 
     * If the client is behind a proxy ex Cloudflare, that IP would be 
     * returned instead.
     * 
     * @return The IP address.
     */    
    public String getRemoteAddress()
    {
        return (String)execRequestMethod("getRemoteAddr");
    }
    
    /**
     * Returns the fully qualified host name the request was made from.
     * 
     * @return The FQ name.
     */
    public String getRemoteHost()
    {
        return (String)execRequestMethod("getRemoteHost");
    }
    
    /**
     * Returns the port the clients request was made from.
     * 
     * @return The port.
     */
    public int getRemotePort()
    {
        return (int)execRequestMethod("getRemotePort");
    }
    
    // TODO: setAttribute(name, value)
    // TODO: removeAttribute(name)

    /**
     * Returns the language local of the request.
     * 
     * @return The language.
     */
    public Locale getLocale()
    {
        return (Locale)execRequestMethod("getLocale");
    }
    
    /**
     * Returns the accepted languages of the client.
     * 
     * @return The languages.
     */
    public Iterable<Locale> getLocales()
    {
        Enumeration<Locale> enumeration = (Enumeration<Locale>)execRequestMethod("getLocales");
        
        return Collections.list(enumeration);
    }
    
    // TODO: isSecure() ? Shouldn't all communication be secure by default?
    // TODO: getRequestDispatcher(path)
    
    
    /**
     * Returns the IP the request was received on.
     * 
     * @return The IP.
     */
    public String getLocalAddress()
    {
        return (String)execRequestMethod("getLocalAddr");
    }
    
    /**
     * Returns the host name the request was received on.
     * 
     * @return The host name.
     */
    public String getLocalName()
    {
        return (String)execRequestMethod("getLocalName");
    }
    
    /**
     * Returns the port the request was received on.
     * 
     * @return Port number.
     */
    public int getLocalPort()
    {
        return (int)execRequestMethod("getLocalPort");
    }
    
    //TODO: getServletContext()
    
    
    /**
     * Returns the local path for the specified path
     * 
     * @param path path to 
     * @return 
     */
    public File getFileByPath(String path)
    {
        String context = getContextPath();
        Object servletContext = execRequestMethod("getServletContext");
        String filePath = (String)execMethod(servletContext, "getRealPath", path);
        
        if(filePath == null) return null;
        
        return new File(filePath);
    }
    
    private Object getParameterizedWrapper(JSONObject parameters, String path, String method, JSONObject data)
    {
        if(request.getClass().getName().startsWith("javax.")) return new JavaEEParameterizedRequest(request, parameters);
        else return new JakartaParameterizedRequest(request, parameters, path, method, data);
    }
    
    private Class getRequestType()
    {
        if(request.getClass().getName().startsWith("javax.")) return javax.servlet.ServletRequest.class;
        else return jakarta.servlet.ServletRequest.class;
    }
    
    private Class getResponseType()
    {
        if(request.getClass().getName().startsWith("javax.")) return javax.servlet.ServletResponse.class;
        else return jakarta.servlet.ServletResponse.class;
    }
    
    private Object getRedirectedResponse(HttpResponse response)
    {
        if(request.getClass().getName().startsWith("javax.")) return new JavaEERedirectedResponse(response.getResponse());
        else return new JakartaRedirectedResponse(response.getResponse());
    }
    
    private Service loadService(Object request, String path)
    {
        ServiceLoader loader = ServiceLoader.getInstance();
        
        if(request.getClass().getName().startsWith("javax.")) return loader.get((javax.servlet.http.HttpServletRequest)request);
        else return loader.get((jakarta.servlet.http.HttpServletRequest)request);
    }

    /**
     * Call a service at the specified path and return the resulting stream of
     * data.
     * 
     * @param path url path of the service to call
     * @param method the HTTP method to use when calling the service
     * @param data input data for the call
     * @param response http response object
     * @return a stream of data returned by the service
     * @deprecated HttpResponse is never used, so this version is deprecated
     */
    @Deprecated
    public Iterable<JSONObject> call(String path, String method, JSONObject data, HttpResponse response)
    {
        return call(path, method, data);
    }
    
    /**
     * Call a service at the specified path and return the resulting stream of
     * data. The call to the service will use the same HTTP method as the current
     * request.
     * 
     * @param path url path of the service to call
     * @return a stream of data returned by the service
     */
    public Iterable<JSONObject> call(String path)
    {
        return call(path, getMethod(), null);
    }
    
    /**
     * Call a service at the specified path and return the resulting stream of
     * data.
     * 
     * @param path url path of the service to call
     * @param method the HTTP method to use when calling the service
     * @return a stream of data returned by the service
     */
    public Iterable<JSONObject> call(String path, String method)
    {
        return call(path, method, null);
    }
    
    /**
     * Call a service at the specified path and return the resulting stream of
     * data.
     * 
     * @param path url path of the service to call
     * @param method the HTTP method to use when calling the service
     * @param data input data for the call
     * @return a stream of data returned by the service
     */
    public Iterable<JSONObject> call(String path, String method, JSONObject data)
    {
        var request = getParameterizedWrapper(new JSONObject(), path, method, data);
        var wrapped = new HttpRequest(request);
        var service = loadService(request, path);

        while(service instanceof Routable) service = ((Routable)service).getDestinationService(wrapped);
        if(!(service instanceof Processable)) throw new ConvirganceException("Service at " + path + " must implement Processable");
        
        return ((Processable)service).process(wrapped);
    }

    /**
     * Include a page in the flow of processing
     * 
     * @param path path to the page or servlet
     * @param parameters override request parameters with these values
     * @param response http response object 
     */
    public void include(String path, JSONObject parameters, HttpResponse response)
    {
        var dispatcher = execRequestMethod("getRequestDispatcher", path);
        var request = getParameterizedWrapper(parameters, null, null, null);
        var types = new Class[]{ getRequestType(), getResponseType() };
        
        execMethod(dispatcher, "include", types, request, response.getResponse());
    }

    /**
     * Forward the flow of processing to another page or servlet
     * 
     * @param path path to the page or servlet
     * @param parameters override request parameters with these values
     * @param response http response object 
     */
    public void forward(String path, JSONObject parameters, HttpResponse response)
    {
        var dispatcher = execRequestMethod("getRequestDispatcher", path);
        var request = getParameterizedWrapper(parameters, null, null, null);
        var types = new Class[]{ getRequestType(), getResponseType() };
        
        execMethod(dispatcher, "forward", types, request, response.getResponse());
    }
}
