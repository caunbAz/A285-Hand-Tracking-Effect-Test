package com.ag.sampleadsfirstflow.creation

import androidx.core.content.FileProvider

/** Own subclass so the manifest entry never collides with a FileProvider declared by an SDK. */
class CreationFileProvider : FileProvider()
