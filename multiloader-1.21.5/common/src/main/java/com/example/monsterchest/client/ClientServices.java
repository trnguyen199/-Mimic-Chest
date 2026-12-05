package com.example.monsterchest.client;

import com.example.monsterchest.platform.Services;
import com.example.monsterchest.platform.services.IClientPlatformHelper;

public class ClientServices {
    public static final IClientPlatformHelper CLIENT = Services.load(IClientPlatformHelper.class);
}
