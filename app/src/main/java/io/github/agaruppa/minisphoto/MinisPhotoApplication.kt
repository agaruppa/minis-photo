package io.github.agaruppa.minisphoto

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.bitmapFactoryExifOrientationStrategy
import coil3.decode.ExifOrientationStrategy
import coil3.decode.StaticImageDecoder
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import io.github.agaruppa.minisphoto.ui.theme.MinisPaletteProvider
import io.github.agaruppa.minisphoto.decoder.AvifCoilDecoder
import io.github.agaruppa.minisphoto.decoder.RawCoilDecoder

class MinisPhotoApplication : Application(), SingletonImageLoader.Factory {
    companion object {
        lateinit var instance: MinisPhotoApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Палитра Minis (SPEC-IRIS §7.2): тёплый кэш в StateFlow, ContentObserver на
        // провайдер лончера, фоновое обновление. Лончера нет — палитры нет, без падений.
        runCatching { MinisPaletteProvider.install(this) }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .bitmapFactoryExifOrientationStrategy(ExifOrientationStrategy.RESPECT_ALL)
            .components {
                add(AvifCoilDecoder.Factory())
                add(RawCoilDecoder.Factory())
                add(coil3.svg.SvgDecoder.Factory())
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    add(StaticImageDecoder.Factory())
                }
            }
            .build()
    }
}
