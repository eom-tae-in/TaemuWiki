package cafe.member;

import cafe.common.CurrentMember;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members")
public class MemberController {
    private final MemberService memberService;
    private final PasswordEncoder encoder;

    public MemberController(MemberService memberService, PasswordEncoder encoder) {
        this.memberService = memberService;
        this.encoder = encoder;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberView join(@Valid @RequestBody JoinRequest request) {
        return memberService.join(request.loginId(), encoder.encode(request.password()), request.name());
    }

    @GetMapping("/me")
    public MemberView me(@CurrentMember Long memberId) {
        return memberService.member(memberId);
    }

    public record JoinRequest(
            @NotNull @Pattern(regexp = "[a-z0-9]{4,20}", message = "영문 소문자와 숫자 4~20자예요") String loginId,
            @NotNull @Pattern(regexp = "[!-~]{8,64}", message = "영문, 숫자, 기호 8~64자예요") String password,
            @NotBlank @Size(max = 50) String name) {

        @Override
        public String toString() {
            return "JoinRequest[loginId=" + loginId + "]";                // 비밀번호가 로그에 찍히지 않게
        }
    }
}
