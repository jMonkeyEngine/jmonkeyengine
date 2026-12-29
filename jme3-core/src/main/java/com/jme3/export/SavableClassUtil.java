/*
 * Copyright (c) 2009-2021 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.export;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * <code>SavableClassUtil</code> contains various utilities to handle
 * Savable classes. The methods are general enough to not be specific to any
 * particular implementation.
 * Currently it will remap any classes from old paths to new paths
 * so that old J3O models can still be loaded.
 *
 * @author mpowell
 * @author Kirill Vainer
 */
public class SavableClassUtil {

    private static final HashMap<String, String> CLASS_REMAPPINGS = new HashMap<>();

    private static void addRemapping(String oldClass, Class<? extends Savable> newClass) {
        CLASS_REMAPPINGS.put(oldClass, newClass.getName());
    }

    static {
        // Even though we no longer include Blender loading as part of the engine,
        // we leave this line in so that old j3os will still work and just not
        // load that data.  -pspeed:2020-04-19
        addRemapping("com.jme3.scene.plugins.blender.objects.Properties", NullSavable.class);
    }

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private SavableClassUtil() {
    }

    /**
     * Maps a legacy class name to its current name.
     *
     * @param className class name
     * @return current class name, or {@code className} if not remapped
     */
    public static String remapClass(String className) {
        String result = CLASS_REMAPPINGS.get(className);
        if (result == null) {
            return className;
        } else {
            return result;
        }
    }

    /**
     * Tests whether a class implements {@link Savable}.
     *
     * @param clazz class
     * @return true if it implements Savable
     */
    public static boolean isImplementingSavable(Class clazz) {
        boolean result = Savable.class.isAssignableFrom(clazz);
        return result;
    }

    /**
     * Returns the versions of a class and each savable superclass, starting with the class.
     *
     * @param clazz class
     * @return versions
     * @throws IOException if a version field cannot be read
     */
    @SuppressWarnings("unchecked")
    public static int[] getSavableVersions(Class<? extends Savable> clazz) throws IOException {
        ArrayList<Integer> versionList = new ArrayList<>();
        Class superclass = clazz;
        do {
            versionList.add(getSavableVersion(superclass));
            superclass = superclass.getSuperclass();
        } while (superclass != null && SavableClassUtil.isImplementingSavable(superclass));

        int[] versions = new int[versionList.size()];
        for (int i = 0; i < versionList.size(); i++) {
            versions[i] = versionList.get(i);
        }
        return versions;
    }

    /**
     * Returns the version a class declares in its {@code SAVABLE_VERSION} field.
     *
     * @param clazz class
     * @return version, or 0 if the class does not declare one
     * @throws IOException if the field cannot be read
     */
    @SuppressWarnings("unchecked")
    public static int getSavableVersion(Class<? extends Savable> clazz) throws IOException {
        try {
            Field field = clazz.getField("SAVABLE_VERSION");
            Class<? extends Savable> declaringClass = (Class<? extends Savable>) field.getDeclaringClass();
            if (declaringClass == clazz) {
                return field.getInt(null);
            } else {
                return 0; // This class doesn't declare this field, e.g. version == 0
            }
        } catch (IllegalAccessException ex) {
            IOException ioEx = new IOException();
            ioEx.initCause(ex);
            throw ioEx;
        } catch (IllegalArgumentException ex) {
            throw ex; // can happen if SAVABLE_VERSION is not static
        } catch (NoSuchFieldException ex) {
            return 0; // not using versions
        }
    }

    /**
     * Returns the version of a class in a savable's hierarchy that it was saved with.
     *
     * @param savable savable
     * @param desiredClass class in the hierarchy
     * @param versions saved versions of the classes in the hierarchy
     * @param formatVersion version of the format the savable was saved in
     * @return saved version
     */
    public static int getSavedSavableVersion(Object savable,
            Class<? extends Savable> desiredClass, int[] versions, int formatVersion) {
        return getSavedSavableVersion(savable.getClass(), desiredClass, versions, formatVersion);
    }

    /**
     * Gets the version of {@code desiredClass} a savable of {@code savableType} was saved with,
     * for importers that know the type before the savable is constructed.
     *
     * @param savableType class of the saved savable
     * @param desiredClass class in the hierarchy of {@code savableType} to get the version of
     * @param versions saved versions of the savable classes in the hierarchy
     * @param formatVersion version of the format the savable was saved in
     * @return the saved version
     */
    public static int getSavedSavableVersion(Class<?> savableType,
            Class<? extends Savable> desiredClass, int[] versions, int formatVersion) {
        Class thisClass = savableType;
        int count = 0;

        while (thisClass != desiredClass) {
            thisClass = thisClass.getSuperclass();
            if (thisClass != null && SavableClassUtil.isImplementingSavable(thisClass)) {
                count++;
            } else {
                break;
            }
        }

        if (thisClass == null) {
            throw new IllegalArgumentException(savableType.getName() +
                                               " does not extend " +
                                               desiredClass.getName() + "!");
        } else if (count >= versions.length) {
            if (formatVersion <= 1) {
                return 0; // for buggy versions of j3o
            } else {
                throw new IllegalArgumentException(savableType.getName() +
                                                   " cannot access version of " +
                                                   desiredClass.getName() +
                                                   " because it doesn't implement Savable");
            }
        }
        return versions[count];
    }

    /**
     * fromName creates a new Savable from the provided class name. First registered modules
     * are checked to handle special cases, if the modules do not handle the class name, the
     * class is instantiated directly.
     * @param className the class name to create.
     * @return the Savable instance of the class.
     * @throws InstantiationException thrown if the class does not have an empty constructor.
     * @throws IllegalAccessException thrown if the class is not accessible.
     * @throws InvocationTargetException if the underlying constructor throws an exception
     * @throws ClassNotFoundException thrown if the class name is not in the classpath.
     */
    public static Savable fromName(String className)
            throws ClassNotFoundException, IllegalAccessException,
            InstantiationException, InvocationTargetException {
        return fromName(className, SavableClassFilter.ACCEPT_ALL);
    }

    /**
     * Creates a new Savable after checking the remapped class name against the
     * supplied filter.
     *
     * @param className the class name to create.
     * @param classFilter policy controlling whether the class may be loaded.
     * @return the Savable instance of the class.
     * @throws InstantiationException thrown if the class does not have an empty constructor.
     * @throws IllegalAccessException thrown if the class is not accessible.
     * @throws InvocationTargetException if the underlying constructor throws an exception
     * @throws ClassNotFoundException thrown if the class name is not in the classpath.
     * @throws SecurityException thrown if the filter rejects the class name.
     */
    public static Savable fromName(String className, SavableClassFilter classFilter) 
        throws ClassNotFoundException, IllegalAccessException, InstantiationException, InvocationTargetException {
        return fromName(className, classFilter, null);
    }

    /**
     * Creates a savable from a class name, after checking it against a filter.
     *
     * @param className class name, remapped if legacy
     * @param classFilter filter the class must pass
     * @param additionalClassLoaders extra class loaders to search, or null
     * @return new savable
     * @throws ClassNotFoundException if the class is not found
     * @throws IllegalAccessException if the constructor is inaccessible
     * @throws InstantiationException if the class cannot be instantiated
     * @throws InvocationTargetException if the constructor throws
     * @throws SecurityException if the filter rejects the class
     */
    public static Savable fromName(String className, SavableClassFilter classFilter, Collection<ClassLoader> additionalClassLoaders) 
        throws ClassNotFoundException, IllegalAccessException, InstantiationException, InvocationTargetException {
        className = remapClass(className);
        if (classFilter == null) {
            throw new NullPointerException("classFilter");
        }
        if (!classFilter.isAllowed(className)) {
            throw new SecurityException("Savable class rejected by filter: " + className);
        }

        Constructor noArgConstructor = findNoArgConstructor(className, additionalClassLoaders);
        noArgConstructor.setAccessible(true);
        try {
            return (Savable) noArgConstructor.newInstance();
        } catch (InvocationTargetException | InstantiationException e) {
            Logger.getLogger(SavableClassUtil.class.getName()).log(
                    Level.SEVERE, "Could not access constructor of class ''{0}" + "''! \n"
                    + "Some types need to have the BinaryImporter set up in a special way. Please double-check the setup.", className);
            throw e;
        } catch (IllegalAccessException e) {
            Logger.getLogger(SavableClassUtil.class.getName()).log(
                    Level.SEVERE, "{0} \n"
                    + "Some types need to have the BinaryImporter set up in a special way. Please double-check the setup.", e.getMessage());
            throw e;
        }
    }


    /**
     * @param className class name, remapped if legacy
     * @param loaders class loaders to search, or null for the default
     * @return new savable
     * @throws InstantiationException if the class cannot be instantiated
     * @throws InvocationTargetException if the constructor throws
     * @throws NoSuchMethodException if there is no no-argument constructor
     * @throws IllegalAccessException if the constructor is inaccessible
     * @throws ClassNotFoundException if the class is not found
     * @throws IOException not thrown; declared for compatibility
     * @deprecated use {@link #fromName(java.lang.String)} instead
     */
    @Deprecated
    public static Savable fromName(String className, List<ClassLoader> loaders) throws InstantiationException,
            InvocationTargetException, NoSuchMethodException,
            IllegalAccessException, ClassNotFoundException, IOException {
        if (loaders == null) {
            return fromName(className);
        }

        String newClassName = remapClass(className);
        synchronized (loaders) {
            for (ClassLoader classLoader : loaders) {
                if (classLoader == null) {
                    continue;
                }
                final Class<?> loadedClass;
                try {
                    loadedClass = classLoader.loadClass(newClassName);
                } catch (final ClassNotFoundException e) {
                    continue;
                }
                try {
                    return (Savable) loadedClass.newInstance();
                } catch (InstantiationException | IllegalAccessException e) {
                }
            }
        }

        return fromName(className);
    }

    /**
     * Use reflection to gain access to the no-arg constructor of the named
     * class.
     *
     * @return the pre-existing constructor (not null)
     */
    @SuppressWarnings("unchecked")
    private static Constructor findNoArgConstructor(String className, Collection<ClassLoader> additionalClassLoaders)
            throws ClassNotFoundException, InstantiationException {
        Class clazz = findSavableClass(className, additionalClassLoaders);
        Constructor result;
        try {
            result = clazz.getDeclaredConstructor();
        } catch (NoSuchMethodException e) {
            throw new InstantiationException(
                    "Loading requires a no-arg constructor, but class "
                    + className + " lacks one.");
        }

        return result;
    }

    /**
     * Loads the savable class named {@code className}, after remapping the name and checking it
     * against {@code classFilter}.
     *
     * @param className name of the class, as saved
     * @param classFilter policy controlling whether the class may be loaded (not null)
     * @param additionalClassLoaders class loaders to try if the class is not found otherwise,
     *                               or null
     * @return the class
     * @throws ClassNotFoundException if the class is not found
     * @throws InstantiationException if the class does not implement Savable
     * @throws SecurityException if the filter rejects the class name
     */
    public static Class<?> loadSavableClass(String className, SavableClassFilter classFilter,
            Collection<ClassLoader> additionalClassLoaders) throws ClassNotFoundException, InstantiationException {
        className = remapClass(className);
        if (classFilter == null) {
            throw new NullPointerException("classFilter");
        }
        if (!classFilter.isAllowed(className)) {
            throw new SecurityException("Savable class rejected by filter: " + className);
        }
        return findSavableClass(className, additionalClassLoaders);
    }

    /**
     * Creates a savable of {@code type}, passing {@code capsule} to its constructor if it has one
     * accepting an {@link InputCapsule}, otherwise using its parameterless constructor.
     *
     * @param capsule capsule the savable is read from
     * @param type savable class to create
     * @return the new savable, not yet read
     * @throws InstantiationException if the class has neither constructor, or is abstract
     * @throws IllegalAccessException if the constructor is not accessible
     * @throws InvocationTargetException if the constructor throws an exception
     */
    public static Savable fromName(InputCapsule capsule, Class<?> type)
            throws IllegalAccessException, InstantiationException, InvocationTargetException {
        Constructor constructor;
        Object[] args;
        try {
            constructor = type.getDeclaredConstructor(InputCapsule.class);
            args = new Object[] {capsule};
        } catch (NoSuchMethodException e) {
            try {
                constructor = type.getDeclaredConstructor();
                args = new Object[0];
            } catch (NoSuchMethodException ex) {
                throw new InstantiationException("Savable class " + type.getName() + " must have a constructor accepting an "
                        + InputCapsule.class.getName() + " or a parameterless constructor.");
            }
        }
        constructor.setAccessible(true);
        try {
            return (Savable) constructor.newInstance(args);
        } catch (InvocationTargetException | InstantiationException | IllegalAccessException e) {
            Logger.getLogger(SavableClassUtil.class.getName()).log(
                    Level.SEVERE, "Could not construct class \"{0}\". "
                    + "Some types need to have the BinaryImporter set up in a special way. Please double-check the setup.", type.getName());
            throw e;
        }
    }

    private static Class findSavableClass(String className, Collection<ClassLoader> additionalClassLoaders)
            throws ClassNotFoundException, InstantiationException {
        Class clazz = null;
        
        try {
            clazz = Class.forName(className);
        } catch (ClassNotFoundException e) {
            if (additionalClassLoaders != null) {
                for (ClassLoader classLoader : additionalClassLoaders) {
                    if (classLoader == null) {
                        continue;
                    }
                    try {
                        clazz = Class.forName(className, true, classLoader);
                        break;
                    } catch (ClassNotFoundException ex) {
                        // ignore
                    }
                }
            }
            if (clazz == null) {
                throw e;
            }
        }

        if (!SavableClassUtil.isImplementingSavable(clazz)) {
            throw new InstantiationException("Class " + className + " does not implement Savable.");
        }
        return clazz;
    }
}
