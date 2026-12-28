/*
 * The MIT License
 *
 * Copyright 2025 jbanes.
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

import com.invirgance.convirgance.ConvirganceException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Enumeration;

/**
 * Provides access to user's HTTP session information
 * 
 * @author jbanes
 */
public class Session
{
    private Object session;

    public Session(Object session)
    {
        this.session = session;
    }
    
    private Object execSessionMethod(String methodName, Object... parameters)
    {
        Class clazz = session.getClass();
        Class[] types = new Class[parameters.length];
        Method method;
        
        for(int i=0; i<parameters.length; i++) types[i] = parameters[i].getClass();
        
        try
        {
            
            method = clazz.getMethod(methodName, types);
            
            method.setAccessible(true);
            
            return method.invoke(session, parameters);
        }
        catch(Exception e) { throw new ConvirganceException(e); }
    }
    
    /**
     * Returns a string containing the unique identifier assigned to this session. The identifier is assigned by the servlet container and is implementation dependent.
     * 
     * @return a string specifying the identifier assigned to this session
     */
    public String getId()
    {
        return (String)execSessionMethod("getId");
    }
    
    /**
     * Returns the object bound with the specified name in this session, or 
     * <code>null</code> if no object is bound under the name.
     * 
     * @param name a string specifying the name of the object
     * @return the object with the specified name
     * @exception IllegalStateException if this method is called on an invalidated session
     */
    public Object getAttribute(String name)
    {
        return execSessionMethod("getAttribute", name);
    }
    
    /**
     * Binds an object to this session, using the name specified. If an object
     * of the same name is already bound to the session, the object is replaced.
     * 
     * @param name the name to which the object is bound
     * @param value the object to be bound
     * @exception IllegalStateException if this method is called on an invalidated session
     */
    public void setAttribute(String name, Object value)
    {
        Class clazz = session.getClass();
        Class[] types = {String.class, Object.class};
        
        try
        {
            clazz.getMethod("setAttribute", types).invoke(session, new Object[]{name, value});
        }
        catch(Exception e) { throw new ConvirganceException(e); }
    }
    
    /**
     * Returns an <code>Iterator</code> of String objects containing the names of all the 
     * objects bound to this session.
     * 
     * @return an <code>Iterator</code> of String objects specifying the names of all the objects bound to this session
     * @exception IllegalStateException if this method is called on an invalidated session
     */
    public Iterable<String> getAttributeNames()
    {
        Enumeration<String> enumeration = (Enumeration<String>)execSessionMethod("getAttributeNames");
        
        return Collections.list(enumeration);
    }
    
    /**
     * Invalidates this session then unbinds any objects bound to it.
     */
    public void invalidate()
    {
        execSessionMethod("invalidate");
    }
    
    /**
     * Returns the time when this session was created, measured in milliseconds since midnight January 1, 1970 GMT.
     * 
     * @return a long specifying when this session was created, expressed in milliseconds since 1/1/1970 GMT
     * @throws IllegalStateException if this method is called on an invalidated session
     */
    public long getCreationTime()
    {
        return (long)execSessionMethod("getCreationTime");
    }
}
