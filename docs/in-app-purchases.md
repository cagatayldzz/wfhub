# In-app purchases

The Store screen (Settings > Store) sells WFHub gold and "Remove ads". It is separate from the Market tab, which shows Warframe Market orders.
Create these products in App Store Connect and Google Play Console; until they exist the Store shows "—" as the price.

| Gold | Price (test) | App Store (consumable) | Google Play (one-time product) |
| --- | --- | --- | --- |
| 200 | $0.99 | `com.wfhub.cagatayldzz.gold.small` | `gold_small` |
| 550 | $2.99 | `com.wfhub.cagatayldzz.gold.medium` | `gold_medium` |
| 1200 | $5.99 | `com.wfhub.cagatayldzz.gold.large` | `gold_large` |
| 2600 | $11.99 | `com.wfhub.cagatayldzz.gold.xlarge` | `gold_xlarge` |
| 6000 | $24.99 | `com.wfhub.cagatayldzz.gold.huge` | `gold_huge` |

"Remove ads" is `com.wfhub.cagatayldzz.removeads` on both (non-consumable).

Every app icon but the usual one costs 200 gold, once. Gold is kept on the device and in iCloud (iPhone) or Android Auto Backup, because the
stores do not restore consumables.

To try purchases on the iPhone simulator, run the WFHub scheme **from Xcode**: it uses `apps/wfhub-ios/WFHub.storekit`. `ios:install` does not.
