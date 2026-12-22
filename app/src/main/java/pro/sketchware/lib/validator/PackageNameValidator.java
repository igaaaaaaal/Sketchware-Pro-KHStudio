package pro.sketchware.lib.validator;

import android.content.Context;

import com.google.android.material.textfield.TextInputLayout;

import java.util.regex.Pattern;

import a.a.a.MB;
import a.a.a.uq;
import pro.sketchware.R;

public class PackageNameValidator extends MB {

    private static final int MAX_PACKAGE_LENGTH = 120;
    private static final Pattern packagePattern =
            Pattern.compile("([a-zA-Z_][a-zA-Z0-9_]*\\.)+[a-zA-Z_][a-zA-Z0-9_]*");

    public PackageNameValidator(Context context, TextInputLayout textInputLayout) {
        super(context, textInputLayout);
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        String value = s == null ? "" : s.toString().trim();

        if (value.length() > MAX_PACKAGE_LENGTH) {
            b.setErrorEnabled(true);
            b.setError(a.getString(
                    e == 0 ? R.string.invalid_value_max_lenth : e,
                    MAX_PACKAGE_LENGTH
            ));
            d = false;
            return;
        }

        if (!value.contains(".")) {
            b.setErrorEnabled(true);
            b.setError(a.getString(R.string.myprojects_settings_message_contain_dot));
            d = false;
            return;
        }

        if (!packagePattern.matcher(value).matches()) {
            b.setErrorEnabled(true);
            b.setError(a.getString(R.string.invalid_value_rule_2));
            d = false;
            return;
        }

        String[] reservedWords = uq.b;
        if (reservedWords != null) {
            for (String packagePart : value.split("\\.")) {
                for (String reservedWord : reservedWords) {
                    if (reservedWord != null && reservedWord.equals(packagePart)) {
                        b.setErrorEnabled(true);
                        b.setError(a.getString(R.string.logic_editor_message_reserved_keywords));
                        d = false;
                        return;
                    }
                }
            }
        }

        b.setErrorEnabled(false);
        b.setError(null);
        d = true;
    }
}
