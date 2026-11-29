package com.quranforwomen.app.data

import com.quranforwomen.app.platform.PlatformContext
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLGeocoder
import platform.CoreLocation.CLHeading
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.CLPlacemark
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLLocationAccuracyKilometer
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierIslamicUmmAlQura
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSError
import platform.Foundation.NSTimeZone
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.NSObject
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import kotlin.math.floor

/** Foundation's Umm al-Qura calendar, read at noon UTC as Android's ICU is. */
actual object UmmAlQura {
    private val calendar: NSCalendar by lazy {
        NSCalendar(calendarIdentifier = NSCalendarIdentifierIslamicUmmAlQura).apply {
            timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
        }
    }

    actual fun of(epochDay: Long): HijriDay {
        val date = NSDate.dateWithTimeIntervalSince1970(epochDay * 86_400.0 + 12 * 3_600.0)
        val parts = calendar.components(NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay, fromDate = date)
        return HijriDay(parts.year.toInt(), parts.month.toInt(), parts.day.toInt())
    }

    actual fun start(year: Int, month: Int): Long {
        val parts = NSDateComponents().apply {
            this.year = year.toLong()
            this.month = month.toLong()
            day = 1
            hour = 12
        }
        val date = calendar.dateFromComponents(parts) ?: return 0
        return floor(date.timeIntervalSince1970 / 86_400.0).toLong()
    }
}

/** Core Location: one fix at city accuracy, the true heading, and Apple's place names. */
actual class DeviceLocation actual constructor(context: PlatformContext) {
    private var onFix: ((Pair<Double, Double>?) -> Unit)? = null
    private var onHeading: ((Double) -> Unit)? = null
    private var onUnreliable: ((Boolean) -> Unit)? = null

    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            val last = didUpdateLocations.lastOrNull() as? CLLocation ?: return
            manager.stopUpdatingLocation()
            val callback = onFix ?: return
            onFix = null
            last.coordinate.useContents { callback(latitude to longitude) }
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
            val callback = onFix ?: return
            onFix = null
            // The last place the phone knew, if any.
            callback(manager.location?.coordinate?.useContents { latitude to longitude })
        }

        override fun locationManager(manager: CLLocationManager, didUpdateHeading: CLHeading) {
            val heading = if (didUpdateHeading.trueHeading >= 0) didUpdateHeading.trueHeading else didUpdateHeading.magneticHeading
            onUnreliable?.invoke(didUpdateHeading.headingAccuracy < 0 || didUpdateHeading.headingAccuracy > 25)
            onHeading?.invoke(heading)
        }

        override fun locationManagerShouldDisplayHeadingCalibration(manager: CLLocationManager): Boolean = true
    }

    private val manager = CLLocationManager().apply {
        delegate = this@DeviceLocation.delegate
        desiredAccuracy = kCLLocationAccuracyKilometer
    }

    actual fun hasPermission(): Boolean = manager.authorizationStatus.let {
        it == kCLAuthorizationStatusAuthorizedWhenInUse || it == kCLAuthorizationStatusAuthorizedAlways
    }

    actual fun request(onResult: (Pair<Double, Double>?) -> Unit) {
        onFix = onResult
        manager.requestLocation()
    }

    actual fun cityName(lat: Double, lon: Double): Pair<String?, String?> {
        val done = dispatch_semaphore_create(0)
        var result: Pair<String?, String?> = null to null
        CLGeocoder().reverseGeocodeLocation(CLLocation(latitude = lat, longitude = lon)) { marks, _ ->
            val mark = marks?.firstOrNull() as? CLPlacemark
            val name = listOfNotNull(mark?.locality ?: mark?.subAdministrativeArea, mark?.country).joinToString(", ")
            result = name.ifEmpty { null } to mark?.ISOcountryCode
            dispatch_semaphore_signal(done)
        }
        dispatch_semaphore_wait(done, DISPATCH_TIME_FOREVER)
        return result
    }

    actual val hasCompass: Boolean get() = CLLocationManager.headingAvailable()

    actual fun startHeading(lat: Double?, lon: Double?, onUnreliable: (Boolean) -> Unit, onHeading: (Double) -> Unit) {
        this.onHeading = onHeading
        this.onUnreliable = onUnreliable
        manager.headingFilter = 1.0
        manager.startUpdatingHeading()
    }

    actual fun stopHeading() {
        manager.stopUpdatingHeading()
        onHeading = null
        onUnreliable = null
    }
}
