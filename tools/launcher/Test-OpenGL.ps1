param([string]$MesaDir = '', [switch]$CompileOnly)
$ErrorActionPreference = 'Stop'
try {
# Isolated WGL test. Never changes registry, Windows DLLs or the active Java.
if (-not [Environment]::Is64BitProcess) { throw 'Use Windows PowerShell x64.' }
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class MineFluxGL {
    [StructLayout(LayoutKind.Sequential)]
    public struct PFD {
        public ushort size, version; public uint flags;
        public byte type, color, red, redShift, green, greenShift, blue, blueShift, alpha, alphaShift,
          accum, accumRed, accumGreen, accumBlue, accumAlpha, depth, stencil, aux, layer, reserved;
        public uint layerMask, visibleMask, damageMask;
    }
    [DllImport("kernel32.dll", EntryPoint="LoadLibraryExW", ExactSpelling=true, CharSet=CharSet.Unicode, SetLastError=true)] static extern IntPtr LoadLibraryEx(string file, IntPtr reserved, uint flags);
    [DllImport("kernel32.dll", CharSet=CharSet.Ansi, ExactSpelling=true)] static extern IntPtr GetProcAddress(IntPtr h, string name);
    [DllImport("kernel32.dll", EntryPoint="SetDllDirectoryW", ExactSpelling=true, CharSet=CharSet.Unicode, SetLastError=true)] static extern bool SetDllDirectory(string path);
    [DllImport("user32.dll", EntryPoint="CreateWindowExW", ExactSpelling=true, CharSet=CharSet.Unicode, SetLastError=true)] static extern IntPtr CreateWindowExW(uint ex, string cls, string name, uint style, int x,int y,int w,int h, IntPtr parent,IntPtr menu,IntPtr inst,IntPtr param);
    [DllImport("user32.dll")] static extern IntPtr GetDC(IntPtr w);
    [DllImport("user32.dll")] static extern int ReleaseDC(IntPtr w,IntPtr dc);
    [DllImport("user32.dll")] static extern bool DestroyWindow(IntPtr w);
    [DllImport("gdi32.dll")] static extern int ChoosePixelFormat(IntPtr dc, ref PFD p);
    [DllImport("gdi32.dll")] static extern bool SetPixelFormat(IntPtr dc,int id,ref PFD p);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate IntPtr Create(IntPtr dc);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate int Current(IntPtr dc,IntPtr ctx);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate int Delete(IntPtr ctx);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate IntPtr GetProc([MarshalAs(UnmanagedType.LPStr)] string s);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate IntPtr GetString(uint name);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate IntPtr MakeCore(IntPtr dc,IntPtr share,int[] attribs);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate int ChooseMesa(IntPtr dc,ref PFD p);
    [UnmanagedFunctionPointer(CallingConvention.Winapi)] delegate int SetMesa(IntPtr dc,int id,ref PFD p);
    static Delegate Fn(IntPtr lib,string name,Type t) {
        IntPtr p=GetProcAddress(lib,name);
        if(p==IntPtr.Zero) throw new Exception("Missing export: "+name);
        return Marshal.GetDelegateForFunctionPointer(p,t);
    }
    static string Read(GetString get,uint k) { return Marshal.PtrToStringAnsi(get(k)) ?? ""; }
    public static string[] Probe(string dll,bool mesa) {
        // Load exact path, in this disposable subprocess only.
        if(mesa && !SetDllDirectory(System.IO.Path.GetDirectoryName(dll))) throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error(),"SetDllDirectory");
        IntPtr lib=LoadLibraryEx(dll,IntPtr.Zero,0x1100);
        if(lib==IntPtr.Zero) throw new Exception("LoadLibrary failed: "+Marshal.GetLastWin32Error());
        var create=(Create)Fn(lib,"wglCreateContext",typeof(Create));
        var current=(Current)Fn(lib,"wglMakeCurrent",typeof(Current));
        var delete=(Delete)Fn(lib,"wglDeleteContext",typeof(Delete));
        var proc=(GetProc)Fn(lib,"wglGetProcAddress",typeof(GetProc));
        var get=(GetString)Fn(lib,"glGetString",typeof(GetString));
        var w=CreateWindowExW(0,"STATIC","MineFlux GL",0x80000000,0,0,16,16,IntPtr.Zero,IntPtr.Zero,IntPtr.Zero,IntPtr.Zero);
        if(w==IntPtr.Zero) throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error(),"CreateWindowExW");
        IntPtr dc=GetDC(w),legacy=IntPtr.Zero,core=IntPtr.Zero;
        try {
            if(dc==IntPtr.Zero) throw new Exception("GetDC failed");
            PFD p=new PFD();p.size=(ushort)Marshal.SizeOf(typeof(PFD));p.version=1;p.flags=0x25;p.color=24;p.depth=24;
            int id;
            if(mesa) {
                var choose=(ChooseMesa)Fn(lib,"wglChoosePixelFormat",typeof(ChooseMesa));
                var set=(SetMesa)Fn(lib,"wglSetPixelFormat",typeof(SetMesa));
                id=choose(dc,ref p);
                if(id==0 || set(dc,id,ref p)==0) throw new Exception("Mesa pixel format failed");
            } else {
                id=ChoosePixelFormat(dc,ref p);
                if(id==0 || !SetPixelFormat(dc,id,ref p)) throw new Exception("Native pixel format failed");
            }
            legacy=create(dc);
            if(legacy==IntPtr.Zero || current(dc,legacy)==0) throw new Exception("Legacy context failed");
            bool ok=false;
            IntPtr ptr=proc("wglCreateContextAttribsARB");
            long v=ptr.ToInt64();
            if(v!=0 && v!=1 && v!=2 && v!=3 && v!=-1) {
                var make=(MakeCore)Marshal.GetDelegateForFunctionPointer(ptr,typeof(MakeCore));
                foreach(int minor in new int[]{5,2}) {
                    core=make(dc,IntPtr.Zero,new int[]{0x2091,minor==5?4:3,0x2092,minor,0x9126,1,0});
                    if(core!=IntPtr.Zero && current(dc,core)!=0){ok=true;break;}
                    if(core!=IntPtr.Zero){delete(core);core=IntPtr.Zero;}
                }
            }
            return new string[]{Read(get,0x1F02),Read(get,0x1F01),Read(get,0x1F00),ok?"true":"false"};
        } finally {
            current(IntPtr.Zero,IntPtr.Zero);
            if(core!=IntPtr.Zero)delete(core);
            if(legacy!=IntPtr.Zero)delete(legacy);
            ReleaseDC(w,dc);DestroyWindow(w);SetDllDirectory(null);
        }
    }
}
'@
if($CompileOnly){[Console]::Out.WriteLine('WGL C# compiled');exit 0}
$mesa = [bool]$MesaDir
if($mesa){
    $MesaDir = (Resolve-Path -LiteralPath $MesaDir).Path
    $dll = Join-Path $MesaDir 'opengl32.dll'
    if(-not (Test-Path -LiteralPath (Join-Path $MesaDir 'libgallium_wgl.dll') -PathType Leaf)){throw 'libgallium_wgl.dll ausente.'}
    $env:GALLIUM_DRIVER='llvmpipe'
    $env:LIBGL_ALWAYS_SOFTWARE='1'
}else{
    $dll = Join-Path $env:SystemRoot 'System32\opengl32.dll'
}
$result=[MineFluxGL]::Probe($dll,$mesa)
[Console]::Out.WriteLine(([pscustomobject]@{version=$result[0];renderer=$result[1];vendor=$result[2];core=($result[3] -eq 'true')} | ConvertTo-Json -Compress))
exit 0
}catch{
 [Console]::Error.WriteLine($_.Exception.ToString())
 exit 1
}
