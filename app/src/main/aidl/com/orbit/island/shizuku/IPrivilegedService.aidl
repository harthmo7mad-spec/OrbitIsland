package com.orbit.island.shizuku;

import com.orbit.island.shizuku.ShellResult;

interface IPrivilegedService {
    void destroy() = 16777114;
    ShellResult runCommand(in String[] command) = 1;
    int getUid() = 2;
}
