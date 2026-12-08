// WeMod · iOS
// hook: CMessageMgr -AsyncOnAddMsg:MsgWrap:
#import <Foundation/Foundation.h>
#import <objc/runtime.h>

static NSMutableDictionary *gTalkers = nil;
static BOOL gEnabled = YES;
static BOOL gDisplayOnly = NO;
static BOOL gLog = YES;

static NSString *const kRulesPath = @"/var/mobile/Library/Preferences/com.local.wemod.json";

static void WMLoadRules(void) {
    NSString *p = kRulesPath;
    if (![[NSFileManager defaultManager] fileExistsAtPath:p]) {
        p = [[NSBundle mainBundle] pathForResource:@"wemod_rules" ofType:@"json"];
    }
    NSData *d = [NSData dataWithContentsOfFile:p];
    if (!d) return;
    id o = [NSJSONSerialization JSONObjectWithData:d options:0 error:nil];
    if (![o isKindOfClass:[NSDictionary class]]) return;
    gEnabled = [o[@"enabled"] boolValue];
    gDisplayOnly = [o[@"displayMode"] boolValue];
    gLog = o[@"logOriginal"] ? [o[@"logOriginal"] boolValue] : YES;
    gTalkers = [o[@"talkers"] mutableCopy] ?: [NSMutableDictionary dictionary];
    NSLog(@"[WeMod] rules loaded %lu", (unsigned long)gTalkers.count);
}

static NSString *WMRewrite(NSString *talker, NSString *content) {
    if (!gEnabled || !gTalkers || content.length == 0 || talker.length == 0) return nil;
    NSDictionary *r = gTalkers[talker] ?: gTalkers[@"*"];
    if (![r isKindOfClass:[NSDictionary class]]) return nil;
    NSString *mode = r[@"mode"] ?: @"none";

    if ([mode isEqualToString:@"append"]) {
        NSString *t = r[@"text"];
        return t.length ? [content stringByAppendingString:t] : nil;
    }
    if ([mode isEqualToString:@"prefix"]) {
        NSString *t = r[@"text"];
        return t.length ? [t stringByAppendingString:content] : nil;
    }
    if ([mode isEqualToString:@"replace"]) {
        NSString *find = r[@"find"];
        if (find.length && ![content containsString:find]) return nil;
        return r[@"replace"] ?: content;
    }
    if ([mode isEqualToString:@"regex"]) {
        NSString *find = r[@"find"];
        if (!find.length) return nil;
        NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:find options:0 error:nil];
        if (!re) return nil;
        NSRange all = NSMakeRange(0, content.length);
        if ([re numberOfMatchesInString:content options:0 range:all] == 0) return nil;
        return [re stringByReplacingMatchesInString:content options:0 range:all
                                       withTemplate:r[@"replace"] ?: @""];
    }
    if ([mode isEqualToString:@"fake"]) return r[@"text"] ?: content;
    return nil;
}

static NSNumber *WMAsType(NSString *talker) {
    NSDictionary *r = gTalkers[talker] ?: gTalkers[@"*"];
    NSNumber *n = [r isKindOfClass:[NSDictionary class]] ? r[@"asType"] : nil;
    return (n && n.intValue != 0) ? n : nil;
}

%hook CMessageMgr
- (void)AsyncOnAddMsg:(id)msg MsgWrap:(id)wrap {
    @try {
        if (gEnabled && wrap) {
            NSString *talker  = [wrap valueForKey:@"m_nsFromUsr"];
            NSString *content = [wrap valueForKey:@"m_nsContent"];
            NSString *out = WMRewrite(talker, content);
            if (out && ![out isEqualToString:content]) {
                if (gLog) NSLog(@"[WeMod] %@ => %.40@", talker, out);
                [wrap setValue:out forKey:@"m_nsContent"];
                NSNumber *t = WMAsType(talker);
                if (t) [wrap setValue:t forKey:@"m_uiMessageType"];
            }
        }
    } @catch (NSException *e) {
        NSLog(@"[WeMod] hook error: %@", e);
    }
    %orig;
}
%end

%hook MessageData
- (NSString *)m_nsContent {
    NSString *orig = %orig;
    if (gEnabled && gDisplayOnly) {
        NSString *out = WMRewrite([self valueForKey:@"m_nsFromUsr"], orig);
        if (out) return out;
    }
    return orig;
}
%end

%ctor {
    WMLoadRules();
    NSLog(@"[WeMod] loaded");
}
