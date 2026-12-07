package com.nguyenms.music.modules.pack.sandbox;

import com.nguyenms.music.modules.pack.sandbox.Blob;

// everything a sandboxed provider can reach in mochy: its own storage, http through mochy's guarded client, and the log
interface ISandboxHost {
    Blob get(String key);

    void set(String key, in Blob value);

    Blob http(in Blob head, in Blob body);

    void log(String message);
}
